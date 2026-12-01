package co.edu.unipamplona.villadent.modules.users.infrastructure.config;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.users.application.EmailVerificationService;
import co.edu.unipamplona.villadent.modules.users.application.FindUserService;
import co.edu.unipamplona.villadent.modules.users.application.ListUsersService;
import co.edu.unipamplona.villadent.modules.users.application.LoginService;
import co.edu.unipamplona.villadent.modules.users.application.RegisterUserService;
import co.edu.unipamplona.villadent.modules.users.application.SetUserActiveService;
import co.edu.unipamplona.villadent.modules.users.application.UpdateUserIdentityService;
import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationPolicy;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.FindUserUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ListUsersUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.LoginUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.RegisterUserUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendEmailVerificationUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SetUserActiveUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.UpdateUserIdentityUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.AfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.ClinicMailbox;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSender;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationTokenRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.TokenGenerator;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.modules.users.infrastructure.email.SmtpEmailVerificationSender;
import co.edu.unipamplona.villadent.modules.users.infrastructure.security.SecureEmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.infrastructure.transaction.TransactionAfterCommitExecutor;
import co.edu.unipamplona.villadent.shared.email.SmtpEmailClient;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UserConfig {

    @Bean
    public LoginUseCase loginUseCase(
            UserRepository users,
            PasswordHasher passwordHasher,
            TokenGenerator tokenGenerator) {
        return new LoginService(users, passwordHasher, tokenGenerator);
    }

    @Bean
    public RegisterUserUseCase registerUserUseCase(
            UserRepository users,
            PasswordHasher passwordHasher,
            EmailVerificationPolicy emailVerificationPolicy,
            SendEmailVerificationUseCase sendEmailVerificationUseCase) {
        return new RegisterUserService(
                users, passwordHasher, emailVerificationPolicy, sendEmailVerificationUseCase);
    }

    @Bean
    public EmailVerificationPolicy emailVerificationPolicy(ClinicMailbox clinicMailbox, Clock clock) {
        return new EmailVerificationPolicy(clinicMailbox, clock);
    }

    /**
     * One bean for the three email verification use cases: the account creation, the
     * resend and the public confirmation all issue and consume the same kind of token.
     */
    @Bean
    public EmailVerificationService emailVerificationService(
            UserRepository users,
            EmailVerificationTokenRepository tokens,
            EmailVerificationSecrets secrets,
            EmailVerificationSender sender,
            AfterCommitExecutor afterCommit,
            Clock clock) {
        return new EmailVerificationService(users, tokens, secrets, sender, afterCommit, clock);
    }

    @Bean
    public EmailVerificationSecrets emailVerificationSecrets() {
        return new SecureEmailVerificationSecrets();
    }

    // Its own name: the reminders module already owns an `afterCommitExecutor` bean.
    @Bean
    public AfterCommitExecutor emailVerificationAfterCommitExecutor() {
        return new TransactionAfterCommitExecutor();
    }

    /**
     * The confirmation page is part of the frontend: it receives the token in the query
     * string and calls {@code POST /api/v1/auth/verify-email}. The default points at the
     * local development frontend; every environment overrides it with
     * {@code APP_EMAIL_VERIFICATION_URL}.
     */
    @Bean
    public EmailVerificationSender emailVerificationSender(
            SmtpEmailClient smtpEmailClient,
            GetClinicEmailCredentialsUseCase clinicEmailCredentials,
            @Value("${app.email.verification-url:http://localhost:4200/verificar-correo}")
            String confirmationUrl) {
        return new SmtpEmailVerificationSender(
                smtpEmailClient, clinicEmailCredentials, confirmationUrl);
    }

    @Bean
    public ListUsersUseCase listUsersUseCase(UserRepository users) {
        return new ListUsersService(users);
    }

    @Bean
    public SetUserActiveUseCase setUserActiveUseCase(UserRepository users) {
        return new SetUserActiveService(users);
    }

    @Bean
    public FindUserUseCase findUserUseCase(UserRepository users) {
        return new FindUserService(users);
    }

    @Bean
    public UpdateUserIdentityUseCase updateUserIdentityUseCase(UserRepository users) {
        return new UpdateUserIdentityService(users);
    }
}
