package co.edu.unipamplona.villadent.modules.users.infrastructure.config;

import co.edu.unipamplona.villadent.modules.users.application.ChangePasswordService;
import co.edu.unipamplona.villadent.modules.users.application.PlatformStaffPasswordResetService;
import co.edu.unipamplona.villadent.modules.users.application.RequestPasswordResetService;
import co.edu.unipamplona.villadent.modules.users.application.ResetPasswordService;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ChangePasswordUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.RequestPasswordResetUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResetPasswordUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ResetPlatformStaffPasswordUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.AfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetSender;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetTokenRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PlatformPasswordReset;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.TemporaryPasswordFactory;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.modules.users.infrastructure.clinics.EffectiveMailbox;
import co.edu.unipamplona.villadent.modules.users.infrastructure.email.SmtpPasswordResetSender;
import co.edu.unipamplona.villadent.modules.users.infrastructure.security.MustChangePasswordFilter;
import co.edu.unipamplona.villadent.modules.users.infrastructure.security.SecureTemporaryPasswordFactory;
import co.edu.unipamplona.villadent.shared.email.SmtpEmailClient;
import tools.jackson.databind.ObjectMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PasswordResetConfig {

    /** Spring Security's chain runs at -100 and tenancy at -90; this one follows both. */
    private static final int MUST_CHANGE_FILTER_ORDER = -80;

    @Bean
    public RequestPasswordResetUseCase requestPasswordResetUseCase(
            UserRepository users,
            PasswordResetTokenRepository tokens,
            EmailVerificationSecrets secrets,
            PasswordResetSender sender,
            AfterCommitExecutor afterCommit,
            Clock clock) {
        return new RequestPasswordResetService(users, tokens, secrets, sender, afterCommit, clock);
    }

    @Bean
    public ResetPasswordUseCase resetPasswordUseCase(
            UserRepository users,
            PasswordResetTokenRepository tokens,
            EmailVerificationSecrets secrets,
            PasswordHasher passwordHasher,
            Clock clock) {
        return new ResetPasswordService(users, tokens, secrets, passwordHasher, clock);
    }

    @Bean
    public ChangePasswordUseCase changePasswordUseCase(
            UserRepository users, PasswordHasher passwordHasher) {
        return new ChangePasswordService(users, passwordHasher);
    }

    @Bean
    public ResetPlatformStaffPasswordUseCase resetPlatformStaffPasswordUseCase(
            PlatformPasswordReset platformReset,
            PasswordHasher passwordHasher,
            TemporaryPasswordFactory temporaryPasswords) {
        return new PlatformStaffPasswordResetService(
                platformReset, passwordHasher, temporaryPasswords);
    }

    @Bean
    public TemporaryPasswordFactory temporaryPasswordFactory() {
        return new SecureTemporaryPasswordFactory();
    }

    /**
     * The reset page is part of the frontend: it receives the token in the query string
     * and calls {@code POST /api/v1/auth/password/reset}. The default points at the local
     * development frontend; every environment overrides it with
     * {@code APP_EMAIL_PASSWORD_RESET_URL}.
     */
    @Bean
    public PasswordResetSender passwordResetSender(
            SmtpEmailClient smtpEmailClient,
            EffectiveMailbox effectiveMailbox,
            @Value("${app.email.password-reset-url:http://localhost:4200/restablecer-contrasena}")
            String resetUrl) {
        return new SmtpPasswordResetSender(smtpEmailClient, effectiveMailbox, resetUrl);
    }

    @Bean
    public MustChangePasswordFilter mustChangePasswordFilter(
            UserRepository users, ObjectMapper objectMapper) {
        return new MustChangePasswordFilter(users, objectMapper);
    }

    @Bean
    public FilterRegistrationBean<MustChangePasswordFilter> mustChangePasswordFilterRegistration(
            MustChangePasswordFilter filter) {
        FilterRegistrationBean<MustChangePasswordFilter> registration =
                new FilterRegistrationBean<>(filter);
        registration.setOrder(MUST_CHANGE_FILTER_ORDER);
        return registration;
    }
}
