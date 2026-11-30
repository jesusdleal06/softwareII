package co.edu.unipamplona.villadent.shared.email;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the shared mail client for the modules that will send verification mail and
 * the second factor (tasks 14 and 15). There is deliberately no global
 * {@code JavaMailSender} bean: the mailbox belongs to the clinic, and
 * {@code MailSenderAutoConfiguration} is excluded in the application class for that
 * reason.
 */
@Configuration
public class EmailConfig {

    @Bean
    public JavaMailSenderFactory javaMailSenderFactory() {
        return new SmtpJavaMailSenderFactory();
    }

    @Bean
    public SmtpEmailClient smtpEmailClient(JavaMailSenderFactory javaMailSenderFactory) {
        return new SmtpEmailClient(javaMailSenderFactory);
    }
}
