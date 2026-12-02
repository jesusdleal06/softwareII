package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidPasswordResetTokenException;
import co.edu.unipamplona.villadent.modules.users.domain.model.PasswordPolicy;
import co.edu.unipamplona.villadent.modules.users.domain.model.PasswordResetToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResetPasswordUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetTokenRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import java.time.Clock;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes the link and stores the new password.
 *
 * <p>The password is validated before the token is consumed: a rejected password must not
 * spend the link. The account is resolved under the clinic named by the token row, not the
 * clinic the public request happened to resolve.
 */
public class ResetPasswordService implements ResetPasswordUseCase {

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final EmailVerificationSecrets secrets;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    public ResetPasswordService(
            UserRepository users,
            PasswordResetTokenRepository tokens,
            EmailVerificationSecrets secrets,
            PasswordHasher passwordHasher,
            Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.secrets = secrets;
        this.passwordHasher = passwordHasher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void reset(String rawToken, String newPassword) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidPasswordResetTokenException();
        }
        PasswordPolicy.require(newPassword);
        PasswordResetToken.Reference reference = tokens.consume(
                        secrets.hash(rawToken), clock.instant())
                .orElseThrow(InvalidPasswordResetTokenException::new);
        User user = users.findByIdInClinic(reference.clinicId(), reference.userId())
                .orElseThrow(InvalidPasswordResetTokenException::new);
        users.saveInClinic(
                reference.clinicId(), user.changePassword(passwordHasher.hash(newPassword)));
    }
}
