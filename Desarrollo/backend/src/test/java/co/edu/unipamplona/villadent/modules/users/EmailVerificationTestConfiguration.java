package co.edu.unipamplona.villadent.modules.users;

import co.edu.unipamplona.villadent.shared.email.CapturingJavaMailSenderFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Replaces the SMTP transport of the whole mail path with the fake one, so the account
 * creation, the resend and the delivery error run without a mailbox.
 */
@TestConfiguration(proxyBeanMethods = false)
public class EmailVerificationTestConfiguration {

    @Bean
    @Primary
    public CapturingJavaMailSenderFactory capturingJavaMailSenderFactory() {
        return new CapturingJavaMailSenderFactory();
    }
}
