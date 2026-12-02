package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.model.PasswordResetToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.RequestPasswordResetUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.AfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetSender;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetTokenRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues the one-use link of the self-service recovery.
 *
 * <p>It never reveals whether an address exists: an unknown one, an inactive one and an
 * address of another clinic send nothing, and the caller still answers 202. At most three
 * mails leave for one account per hour; the extra requests are answered the same way and
 * issue nothing. A new link invalidates the previous ones of the account.
 *
 * <p>The mail leaves after the commit of the transaction, exactly like the verification
 * link, so a refused delivery never blocks the answer and never leaves a token without its
 * transaction.
 */
public class RequestPasswordResetService implements RequestPasswordResetUseCase {

    private static final Duration WINDOW = Duration.ofHours(1);
    private static final int MAILS_PER_WINDOW = 3;

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final EmailVerificationSecrets secrets;
    private final PasswordResetSender sender;
    private final AfterCommitExecutor afterCommit;
    private final Clock clock;

    public RequestPasswordResetService(
            UserRepository users,
            PasswordResetTokenRepository tokens,
            EmailVerificationSecrets secrets,
            PasswordResetSender sender,
            AfterCommitExecutor afterCommit,
            Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.secrets = secrets;
        this.sender = sender;
        this.afterCommit = afterCommit;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void request(Long clinicId, String email) {
        if (clinicId == null || email == null || email.isBlank()) {
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        User user = users.findByClinicAndEmail(clinicId, normalized)
                .filter(User::isActive)
                .orElse(null);
        if (user == null) {
            return;
        }
        Instant now = clock.instant();
        if (tokens.countCreatedSince(clinicId, user.id(), now.minus(WINDOW)) >= MAILS_PER_WINDOW) {
            return;
        }
        tokens.invalidateActive(clinicId, user.id(), now);
        String rawToken = secrets.newToken();
        tokens.save(PasswordResetToken.issue(secrets.hash(rawToken), user.id(), now));
        afterCommit.execute(() -> sender.sendResetLink(user, rawToken));
    }
}
