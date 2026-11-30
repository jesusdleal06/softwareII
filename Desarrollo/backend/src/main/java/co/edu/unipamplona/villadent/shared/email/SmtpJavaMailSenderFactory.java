package co.edu.unipamplona.villadent.shared.email;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import java.util.Properties;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * The real mailbox: one {@link JavaMailSenderImpl} per clinic and per send, built from
 * the credentials the platform registered for that clinic.
 *
 * <p>STARTTLS is required because a submission port that upgrades the connection is
 * what an application password is meant for, and the timeouts are explicit so a clinic
 * whose provider stops answering fails the send instead of holding the request open.
 */
public class SmtpJavaMailSenderFactory implements JavaMailSenderFactory {

    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 10_000;
    private static final int WRITE_TIMEOUT_MS = 10_000;

    @Override
    public JavaMailSender forCredentials(ClinicEmailCredentials credentials) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(credentials.host());
        sender.setPort(credentials.port());
        sender.setUsername(credentials.user());
        sender.setPassword(credentials.secret());
        sender.setDefaultEncoding("UTF-8");
        sender.setJavaMailProperties(properties());
        return sender;
    }

    private static Properties properties() {
        Properties properties = new Properties();
        properties.put("mail.transport.protocol", "smtp");
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.starttls.enable", "true");
        properties.put("mail.smtp.starttls.required", "true");
        properties.put("mail.smtp.connectiontimeout", Integer.toString(CONNECT_TIMEOUT_MS));
        properties.put("mail.smtp.timeout", Integer.toString(READ_TIMEOUT_MS));
        properties.put("mail.smtp.writetimeout", Integer.toString(WRITE_TIMEOUT_MS));
        return properties;
    }
}
