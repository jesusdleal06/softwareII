package co.edu.unipamplona.villadent.modules.users;

import co.edu.unipamplona.villadent.shared.email.CapturingJavaMailSenderFactory;
import co.edu.unipamplona.villadent.shared.email.EmailLogoLoader;
import java.util.Optional;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Replaces the SMTP transport of the whole mail path with the fake one, so the account
 * creation, the resend and the delivery error run without a mailbox. The logo loader is
 * replaced too: a test must not reach a clinic site, and the brand falls back to the name.
 */
@TestConfiguration(proxyBeanMethods = false)
public class EmailVerificationTestConfiguration {

    @Bean
    @Primary
    public CapturingJavaMailSenderFactory capturingJavaMailSenderFactory() {
        return new CapturingJavaMailSenderFactory();
    }

    @Bean
    @Primary
    public EmailLogoLoader noRemoteLogos() {
        return (url, allowedHosts) -> Optional.empty();
    }
}
