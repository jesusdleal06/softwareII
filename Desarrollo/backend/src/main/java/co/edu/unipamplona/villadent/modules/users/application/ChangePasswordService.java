package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidCurrentPasswordException;
import co.edu.unipamplona.villadent.modules.users.domain.model.PasswordPolicy;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ChangePasswordUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes the own password with the session open. The current password is asked for, so a
 * borrowed session alone cannot take the account away from its owner.
 */
public class ChangePasswordService implements ChangePasswordUseCase {

    private static final String USER_NOT_FOUND = "No se encontró el usuario.";

    private final UserRepository users;
    private final PasswordHasher passwordHasher;

    public ChangePasswordService(UserRepository users, PasswordHasher passwordHasher) {
        this.users = users;
        this.passwordHasher = passwordHasher;
    }

    @Override
    @Transactional
    public void change(Long userId, String currentPassword, String newPassword) {
        User user = users.findById(userId)
                .orElseThrow(() -> new NotFoundException(USER_NOT_FOUND));
        if (currentPassword == null || currentPassword.isBlank()
                || !passwordHasher.matches(currentPassword, user.passwordHash())) {
            throw new InvalidCurrentPasswordException();
        }
        PasswordPolicy.require(newPassword);
        users.save(user.changePassword(passwordHasher.hash(newPassword)));
    }
}
