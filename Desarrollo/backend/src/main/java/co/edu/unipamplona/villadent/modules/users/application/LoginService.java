package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidCredentialsException;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.LoginUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.IssuedToken;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.TokenGenerator;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import org.springframework.transaction.annotation.Transactional;

public class LoginService implements LoginUseCase {

    private final UserRepository users;
    private final PasswordHasher passwordHasher;
    private final TokenGenerator tokenGenerator;

    public LoginService(
            UserRepository users,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator) {
        this.users = users;
        this.passwordHasher = passwordHasher;
        this.tokenGenerator = tokenGenerator;
    }

    /**
     * With a clinic, the account is looked up inside that clinic first. Platform
     * accounts (no clinic) keep working through the global lookup.
     */
    private java.util.Optional<User> resolveUser(LoginCommand command) {
        if (command.clinicId() == null) {
            return users.findByEmail(command.email());
        }
        return users.findByClinicAndEmail(command.clinicId(), command.email())
                .or(() -> users.findByEmail(command.email())
                        .filter(user -> user.clinicId() == null || user.role() == Role.PLATAFORMA));
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResult login(LoginCommand command) {
        User user = resolveUser(command)
                .filter(User::isActive)
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordHasher.matches(command.password(), user.passwordHash())) {
            throw new InvalidCredentialsException();
        }
        IssuedToken token = tokenGenerator.issue(user);
        return new LoginResult(token.token(), token.expiresInSeconds(), user);
    }
}
