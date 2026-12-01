package co.edu.unipamplona.villadent.modules.users.application;

import co.edu.unipamplona.villadent.modules.users.domain.error.EmailNotVerifiedException;
import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidCredentialsException;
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
     * With a clinic, the account is looked up only inside that clinic because the
     * email is unique per clinic. Without one, only platform accounts (no clinic)
     * can log in. On a Host that only fell back to the default clinic (local
     * development), a clinic miss still tries the platform accounts, so the
     * platform admin can sign in there too.
     */
    private java.util.Optional<User> resolveUser(LoginCommand command) {
        if (command.clinicId() != null) {
            java.util.Optional<User> clinicUser =
                    users.findByClinicAndEmail(command.clinicId(), command.email());
            if (clinicUser.isPresent() || command.fallbackClinicId() == null) {
                return clinicUser;
            }
        }
        return users.findByEmail(command.email());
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
        // Only the state of the account is read here, never the mailbox of the clinic:
        // the account is born verified when its clinic cannot deliver a link, so there is
        // no second path that could lock somebody out.
        if (!user.isEmailVerified()) {
            throw new EmailNotVerifiedException();
        }
        IssuedToken token = tokenGenerator.issue(user);
        return new LoginResult(token.token(), token.expiresInSeconds(), user);
    }
}
