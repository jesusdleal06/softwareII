package co.edu.unipamplona.villadent.shared.email;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * The fake transport of the mail tests: it builds a real sender per send, so the whole
 * message path of {@link SmtpEmailClient} runs, but it never opens a socket. It records
 * what would have left and can refuse a send on purpose.
 */
public class CapturingJavaMailSenderFactory implements JavaMailSenderFactory {

    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    private final List<MimeMessage> sent = new CopyOnWriteArrayList<>();
    private final AtomicBoolean refusing = new AtomicBoolean(false);

    @Override
    public JavaMailSender forCredentials(ClinicEmailCredentials credentials) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl() {
            @Override
            public void send(MimeMessage mimeMessage) {
                if (refusing.get()) {
                    throw new MailSendException("the transport refused the message");
                }
                sent.add(mimeMessage);
            }
        };
        sender.setHost(credentials.host());
        sender.setPort(credentials.port());
        sender.setUsername(credentials.user());
        sender.setPassword(credentials.secret());
        return sender;
    }

    /** Makes every send fail, so a test can exercise the delivery error. */
    public void refuseSends(boolean refusing) {
        this.refusing.set(refusing);
    }

    public void clear() {
        sent.clear();
    }

    public int count() {
        return sent.size();
    }

    public List<MimeMessage> messages() {
        return List.copyOf(sent);
    }

    public Optional<MimeMessage> latestTo(String recipient) {
        return sent.reversed().stream().filter(message -> recipient.equals(address(message))).findFirst();
    }

    /** The token of the confirmation link of the last message to that address. */
    public Optional<String> latestTokenTo(String recipient) {
        return latestTo(recipient).map(CapturingJavaMailSenderFactory::tokenOf);
    }

    public static String tokenOf(MimeMessage message) {
        Matcher matcher = TOKEN.matcher(body(message));
        if (!matcher.find()) {
            throw new AssertionError("the message carries no confirmation link: " + body(message));
        }
        return matcher.group(1);
    }

    public static String body(MimeMessage message) {
        try {
            return String.valueOf(message.getContent());
        } catch (MessagingException | java.io.IOException exception) {
            throw new AssertionError("the message has no readable body", exception);
        }
    }

    private static String address(MimeMessage message) {
        try {
            Address[] recipients = message.getRecipients(Message.RecipientType.TO);
            return recipients == null || recipients.length == 0 ? "" : recipients[0].toString();
        } catch (MessagingException exception) {
            throw new AssertionError("the message has no recipients", exception);
        }
    }
}
