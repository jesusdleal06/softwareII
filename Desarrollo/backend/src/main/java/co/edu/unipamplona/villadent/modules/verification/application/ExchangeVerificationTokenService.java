package co.edu.unipamplona.villadent.modules.verification.application;

import co.edu.unipamplona.villadent.modules.verification.domain.error.CodeExpiredException;
import co.edu.unipamplona.villadent.modules.verification.domain.error.TooManyAttemptsException;
import co.edu.unipamplona.villadent.modules.verification.domain.error.VerificationPendingException;
import co.edu.unipamplona.villadent.modules.verification.domain.model.PhoneVerificationCode;
import co.edu.unipamplona.villadent.modules.verification.domain.model.VerificationToken;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ExchangeVerificationTokenUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.ActiveAppointmentLookup;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationCodeRepository;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationSecrets;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationTokenRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.transaction.annotation.Transactional;

public class ExchangeVerificationTokenService implements ExchangeVerificationTokenUseCase {

    private final VerificationCodeRepository codes;
    private final VerificationTokenRepository tokens;
    private final VerificationSecrets secrets;
    private final ActiveAppointmentLookup activeAppointments;
    private final Clock clock;

    public ExchangeVerificationTokenService(
            VerificationCodeRepository codes,
            VerificationTokenRepository tokens,
            VerificationSecrets secrets,
            ActiveAppointmentLookup activeAppointments,
            Clock clock) {
        this.codes = codes;
        this.tokens = tokens;
        this.secrets = secrets;
        this.activeAppointments = activeAppointments;
        this.clock = clock;
    }

    @Override
    @Transactional
    public VerificationTokenResult exchange(String verificationId) {
        Instant now = clock.instant();
        if (verificationId == null || verificationId.isBlank()) {
            throw new CodeExpiredException();
        }
        String verificationIdHash = secrets.hash(verificationId);
        PhoneVerificationCode verification = codes.findByVerificationIdHash(verificationIdHash)
                .orElseThrow(CodeExpiredException::new);
        if (verification.isExpired(now)) {
            throw new CodeExpiredException();
        }
        if (verification.invalidated()) {
            if (verification.attempts() >= PhoneVerificationCode.MAX_ATTEMPTS) {
                throw new TooManyAttemptsException();
            }
            throw new CodeExpiredException();
        }
        if (verification.isPending()) {
            throw new VerificationPendingException();
        }
        if (!verification.isVerified()) {
            throw new CodeExpiredException();
        }
        if (!codes.markConsumedIfVerified(verificationIdHash, now)) {
            throw new CodeExpiredException();
        }
        String rawToken = secrets.newToken();
        tokens.save(VerificationToken.issue(
                secrets.hash(rawToken),
                verification.phone(),
                now,
                now.plus(VerificationToken.VALIDITY_MINUTES, ChronoUnit.MINUTES)));
        return new VerificationTokenResult(rawToken, activeAppointments.hasActiveAppointment(verification.phone()));
    }
}
