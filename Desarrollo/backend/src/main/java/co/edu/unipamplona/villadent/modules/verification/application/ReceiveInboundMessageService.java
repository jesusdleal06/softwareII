package co.edu.unipamplona.villadent.modules.verification.application;

import co.edu.unipamplona.villadent.modules.patients.domain.ports.drivers.NormalizePhoneUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.model.PhoneVerificationCode;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.AfterCommitScheduler;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationCodeRepository;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationReplySender;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationSecrets;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.transaction.annotation.Transactional;

public class ReceiveInboundMessageService implements ReceiveInboundMessageUseCase {

    static final String VERIFIED_NOTICE =
            "Listo, verificamos tu número. Vuelve a la página para confirmar tu cita.";

    private static final Pattern SIX_DIGITS = Pattern.compile("(?<!\\d)(\\d{6})(?!\\d)");

    private final NormalizePhoneUseCase phones;
    private final VerificationCodeRepository codes;
    private final VerificationSecrets secrets;
    private final VerificationReplySender replySender;
    private final AfterCommitScheduler afterCommit;
    private final Clock clock;

    public ReceiveInboundMessageService(
            NormalizePhoneUseCase phones,
            VerificationCodeRepository codes,
            VerificationSecrets secrets,
            VerificationReplySender replySender,
            AfterCommitScheduler afterCommit,
            Clock clock) {
        this.phones = phones;
        this.codes = codes;
        this.secrets = secrets;
        this.replySender = replySender;
        this.afterCommit = afterCommit;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void receive(InboundMessageCommand command) {
        String phone = phones.normalize(command.phone());
        String code = extractCode(command.text());
        if (code == null) {
            return;
        }
        Optional<PhoneVerificationCode> latest = codes.findLatestByPhone(phone);
        if (latest.isEmpty()) {
            return;
        }
        PhoneVerificationCode verification = latest.get();
        Instant now = clock.instant();
        if (!verification.isUsable(now)) {
            return;
        }
        if (verification.codeHash().equals(secrets.hash(code))) {
            if (codes.markVerifiedIfPending(verification.id(), now)) {
                replyAfterCommit(phone);
            }
            return;
        }
        codes.registerWrongAttempt(verification.id(), now);
    }

    private static String extractCode(String text) {
        if (text == null) {
            return null;
        }
        Matcher matcher = SIX_DIGITS.matcher(text);
        return matcher.find() ? matcher.group(1) : null;
    }

    private void replyAfterCommit(String phone) {
        afterCommit.afterCommit(() -> replySafely(phone));
    }

    private void replySafely(String phone) {
        try {
            replySender.sendReply(phone, VERIFIED_NOTICE);
        } catch (RuntimeException ignored) {
            // The courtesy reply is optional: never affect the verification outcome.
        }
    }
}
