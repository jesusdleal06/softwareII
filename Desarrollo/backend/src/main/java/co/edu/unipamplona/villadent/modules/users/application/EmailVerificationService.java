package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.error.EmailAlreadyVerifiedException;
import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidEmailVerificationTokenException;
import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResendEmailVerificationUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendEmailVerificationUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.VerifyEmailUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.AfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSender;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationTokenRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.time.Clock;
import java.time.Instant;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues, delivers and consumes the confirmation links of staff accounts.
 *
 * <p>Three rules of the data model live here: only the SHA-256 hash of a token is stored,
 * a token lives 24 hours and it is consumed once. The mail is delivered after the commit
 * of the transaction that created the account, so a mailbox that refuses the message
 * leaves the account pending — ready for a resend — instead of erasing it.
 *
 * <p>Whether an account must verify at all is not decided here: it is decided once, at
 * creation, by {@link co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationPolicy}.
 */
public class EmailVerificationService
        implements SendEmailVerificationUseCase, ResendEmailVerificationUseCase, VerifyEmailUseCase {

    private final UserRepository users;
    private final EmailVerificationTokenRepository tokens;
    private final EmailVerificationSecrets secrets;
    private final EmailVerificationSender sender;
    private final AfterCommitExecutor afterCommit;
    private final Clock clock;

    public EmailVerificationService(
            UserRepository users,
            EmailVerificationTokenRepository tokens,
            EmailVerificationSecrets secrets,
            EmailVerificationSender sender,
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
    public void sendTo(User user) {
        issue(user, null);
    }

    @Override
    @Transactional
    public ResentEmailVerification resend(Long userId, Long requestedBy) {
        // Tenant scoped: an account of another clinic is simply not found.
        User user = users.findById(userId).orElseThrow(EmailVerificationService::userNotFound);
        if (user.isEmailVerified()) {
            throw new EmailAlreadyVerifiedException();
        }
        issue(user, requestedBy);
        return new ResentEmailVerification(user.email());
    }

    @Override
    public VerifiedEmail verify(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidEmailVerificationTokenException();
        }
        Instant now = clock.instant();
        EmailVerificationToken.Reference reference = tokens.consume(secrets.hash(rawToken), now)
                .orElseThrow(InvalidEmailVerificationTokenException::new);
        // The confirmation link is opened with no clinic in the request. The token names the
        // clinic of the account, so the account is resolved and marked under that clinic; row
        // level security would otherwise hide it from a public request scoped elsewhere.
        return TenantContext.callWith(reference.clinicId(), () -> {
            User user = users.findById(reference.userId())
                    .orElseThrow(InvalidEmailVerificationTokenException::new);
            users.save(user.markEmailVerified(now));
            return new VerifiedEmail(user.email());
        });
    }

    private void issue(User user, Long requestedBy) {
        Instant now = clock.instant();
        String rawToken = secrets.newToken();
        tokens.save(EmailVerificationToken.issue(secrets.hash(rawToken), user.id(), requestedBy, now));
        afterCommit.execute(() -> sender.sendVerificationLink(user, rawToken));
    }

    private static NotFoundException userNotFound() {
        return new NotFoundException("No se encontró el usuario.");
    }
}
