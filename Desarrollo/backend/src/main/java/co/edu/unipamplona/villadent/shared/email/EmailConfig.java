package co.edu.unipamplona.villadent.shared.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the shared mail client for the modules that send verification mail and the
 * second factor (tasks 14 and 15). There is deliberately no global
 * {@code JavaMailSender} bean: the mailbox belongs to a clinic — or to the platform when
 * the clinic has none yet — and {@code MailSenderAutoConfiguration} is excluded in the
 * application class for that reason.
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

    /**
     * Reads the logo a mail carries inline. The caller passes the hosts it trusts, so the
     * client that sends in the background never follows an address a clinic typed freely.
     */
    @Bean
    public EmailLogoLoader emailLogoLoader() {
        return new HttpEmailLogoLoader();
    }

    /**
     * The mailbox of the platform (the "SaaS" account). Empty by default: without a user
     * and an application password there is no platform mailbox, and the callers keep the
     * rule that nothing is sent. The password is an application password — Gmail requires
     * two-step verification to create one — and never belongs in the repository.
     */
    @Bean
    public PlatformMailbox platformMailbox(
            @Value("${app.email.platform.host:smtp.gmail.com}") String host,
            @Value("${app.email.platform.port:587}") int port,
            @Value("${app.email.platform.user:}") String user,
            @Value("${app.email.platform.password:}") String password,
            @Value("${app.email.platform.sender:}") String sender,
            @Value("${app.email.platform.sender-name:AgendaPro}") String senderName) {
        return PlatformMailbox.from(host, port, user, password, sender, senderName);
    }
}
