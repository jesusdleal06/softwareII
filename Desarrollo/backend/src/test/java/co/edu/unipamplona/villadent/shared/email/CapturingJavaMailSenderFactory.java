package co.edu.unipamplona.villadent.shared.email;

import jakarta.mail.Address;
import jakarta.mail.BodyPart;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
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
    public JavaMailSender forMailbox(EmailMailbox mailbox) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl() {
            @Override
            public void send(MimeMessage mimeMessage) {
                if (refusing.get()) {
                    throw new MailSendException("the transport refused the message");
                }
                // As the real transport does: materialize the headers so a multipart body
                // reports its text/plain and text/html parts.
                try {
                    mimeMessage.saveChanges();
                } catch (MessagingException exception) {
                    throw new MailSendException("the message cannot be saved", exception);
                }
                sent.add(mimeMessage);
            }
        };
        sender.setHost(mailbox.host());
        sender.setPort(mailbox.port());
        sender.setUsername(mailbox.user());
        sender.setPassword(mailbox.password());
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

    /** The text/plain body: the plain alternative of a multipart message, or its only body. */
    public static String body(MimeMessage message) {
        return part(message, "text/plain", true);
    }

    /** The text/html body; empty when the message carries no HTML alternative. */
    public static String html(MimeMessage message) {
        return part(message, "text/html", false);
    }

    /** The bytes of the inline image with that Content-ID, when the message carries it. */
    public static Optional<byte[]> inlineImage(MimeMessage message, String contentId) {
        try {
            return inlineImage(message.getContent(), contentId);
        } catch (MessagingException | java.io.IOException exception) {
            throw new AssertionError("the message has no readable body", exception);
        }
    }

    private static Optional<byte[]> inlineImage(Object content, String contentId)
            throws MessagingException, java.io.IOException {
        if (!(content instanceof Multipart multipart)) {
            return Optional.empty();
        }
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart part = multipart.getBodyPart(i);
            String[] ids = part.getHeader("Content-ID");
            if (ids != null && ids.length > 0 && ids[0].contains(contentId)) {
                return Optional.of(part.getInputStream().readAllBytes());
            }
            Optional<byte[]> nested = inlineImage(part.getContent(), contentId);
            if (nested.isPresent()) {
                return nested;
            }
        }
        return Optional.empty();
    }

    private static String part(MimeMessage message, String mimeType, boolean fallbackToFirst) {
        try {
            String found = find(message.getContent(), mimeType);
            if (found != null) {
                return found;
            }
            Object content = message.getContent();
            if (fallbackToFirst && content instanceof Multipart multipart && multipart.getCount() > 0) {
                return String.valueOf(multipart.getBodyPart(0).getContent());
            }
            return content instanceof Multipart ? "" : String.valueOf(content);
        } catch (MessagingException | java.io.IOException exception) {
            throw new AssertionError("the message has no readable body", exception);
        }
    }

    /** The first part of that MIME type, descending into a nested multipart when there is one. */
    private static String find(Object content, String mimeType)
            throws MessagingException, java.io.IOException {
        if (!(content instanceof Multipart multipart)) {
            return null;
        }
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart part = multipart.getBodyPart(i);
            if (part.isMimeType(mimeType)) {
                return String.valueOf(part.getContent());
            }
            String nested = find(part.getContent(), mimeType);
            if (nested != null) {
                return nested;
            }
        }
        return null;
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
