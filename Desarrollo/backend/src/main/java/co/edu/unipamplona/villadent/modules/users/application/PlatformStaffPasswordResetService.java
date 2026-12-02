package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResetPlatformStaffPasswordUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PlatformPasswordReset;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.TemporaryPasswordFactory;
import org.springframework.transaction.annotation.Transactional;

/**
 * The platform administrator's backup when the person cannot receive the mail: a random
 * temporary password, stored only as its hash, and the account flagged as one that must
 * change it before anything else.
 */
public class PlatformStaffPasswordResetService implements ResetPlatformStaffPasswordUseCase {

    private final PlatformPasswordReset platformReset;
    private final PasswordHasher passwordHasher;
    private final TemporaryPasswordFactory temporaryPasswords;

    public PlatformStaffPasswordResetService(
            PlatformPasswordReset platformReset,
            PasswordHasher passwordHasher,
            TemporaryPasswordFactory temporaryPasswords) {
        this.platformReset = platformReset;
        this.passwordHasher = passwordHasher;
        this.temporaryPasswords = temporaryPasswords;
    }

    @Override
    @Transactional
    public String reset(Long clinicId, Long userId) {
        String temporaryPassword = temporaryPasswords.generate();
        platformReset.applyTemporaryPassword(
                clinicId, userId, passwordHasher.hash(temporaryPassword));
        return temporaryPassword;
    }
}
