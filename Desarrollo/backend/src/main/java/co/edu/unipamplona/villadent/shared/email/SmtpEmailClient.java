package co.edu.unipamplona.villadent.shared.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

/**
 * Sends one plain-text mail through an SMTP mailbox. It is the shared client of the mail
 * channel, next to {@code shared.cloudinary.CloudinaryClient}: it holds no state of a
 * module and no port of its own until the modules that write mail define theirs.
 *
 * <p>The mailbox arrives already resolved and decrypted, with its password, and is used
 * only to build the sender of this send; nothing is cached here. A failure of the
 * transport — a refused connection, rejected authentication, an unavailable provider —
 * leaves as {@link EmailDeliveryException}, so a caller never handles a mail library
 * exception and the application password stays out of the message.
 */
public class SmtpEmailClient {

    private final JavaMailSenderFactory senders;

    public SmtpEmailClient(JavaMailSenderFactory senders) {
        this.senders = senders;
    }

    /**
     * Sends one plain-text message. {@code recipient}, {@code subject} and {@code body}
     * come from the module that writes the mail; the mailbox only provides the account.
     */
    public void send(EmailMailbox mailbox, String recipient, String subject, String body) {
        JavaMailSender sender = senders.forMailbox(mailbox);
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            if (mailbox.senderName() == null || mailbox.senderName().isBlank()) {
                helper.setFrom(mailbox.from());
            } else {
                helper.setFrom(mailbox.from(), mailbox.senderName());
            }
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(body, false);
            sender.send(message);
        } catch (MessagingException | MailException | UnsupportedEncodingException exception) {
            throw new EmailDeliveryException("No se pudo enviar el correo. Intenta de nuevo.", exception);
        }
    }
}
