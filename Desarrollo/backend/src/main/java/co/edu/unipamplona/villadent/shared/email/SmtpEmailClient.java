package co.edu.unipamplona.villadent.shared.email;

import jakarta.mail.MessagingException;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;
import jakarta.activation.DataHandler;
import java.io.UnsupportedEncodingException;
import java.util.List;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

/**
 * Sends one mail through an SMTP mailbox. It is the shared client of the mail
 * channel, next to {@code shared.cloudinary.CloudinaryClient}: it holds no state of a
 * module and no port of its own until the modules that write mail define theirs.
 *
 * <p>A message is always sent as plain text, and it can add an HTML alternative — the
 * confirmation mail of the staff, with its button and its fallback link — plus the inline
 * images of its header. When both bodies are present the message is
 * {@code multipart/alternative}, so a client that cannot render HTML still reads the link.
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
        send(mailbox, recipient, subject, body, null, List.of());
    }

    /**
     * Sends one message with an optional HTML alternative. {@code textBody} is always
     * present; a non-null {@code htmlBody} turns the message into {@code multipart/alternative}
     * (plain text first, HTML second), and a null one keeps it plain text.
     */
    public void send(
            EmailMailbox mailbox,
            String recipient,
            String subject,
            String textBody,
            String htmlBody) {
        send(mailbox, recipient, subject, textBody, htmlBody, List.of());
    }

    /**
     * Sends one message whose HTML body may reference inline images by
     * {@code cid:<contentId>}. With images the message becomes
     * {@code multipart/related}: the alternative text and HTML first, the images after,
     * each one marked inline so no client shows it as an attachment.
     */
    public void send(
            EmailMailbox mailbox,
            String recipient,
            String subject,
            String textBody,
            String htmlBody,
            List<InlineImage> inlineImages) {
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
            if (htmlBody == null) {
                helper.setText(textBody, false);
            } else if (inlineImages.isEmpty()) {
                message.setContent(alternative(textBody, htmlBody));
            } else {
                MimeMultipart related = new MimeMultipart("related");
                MimeBodyPart htmlPart = new MimeBodyPart();
                htmlPart.setContent(alternative(textBody, htmlBody));
                related.addBodyPart(htmlPart);
                for (InlineImage image : inlineImages) {
                    MimeBodyPart imagePart = new MimeBodyPart();
                    imagePart.setDataHandler(new DataHandler(
                            new ByteArrayDataSource(image.content(), image.mimeType())));
                    imagePart.setFileName(image.fileName());
                    imagePart.setDisposition(Part.INLINE);
                    imagePart.setHeader("Content-ID", "<" + image.contentId() + ">");
                    related.addBodyPart(imagePart);
                }
                message.setContent(related);
            }
            sender.send(message);
        } catch (MessagingException | MailException | UnsupportedEncodingException exception) {
            throw new EmailDeliveryException("No se pudo enviar el correo. Intenta de nuevo.", exception);
        }
    }

    /**
     * A single alternative part: plain text first, HTML second. Built by hand because the
     * helper's (text, html) overload nests it inside a mixed multipart, which some clients
     * show as an attachment.
     */
    private static MimeMultipart alternative(String textBody, String htmlBody)
            throws MessagingException {
        MimeMultipart multipart = new MimeMultipart("alternative");
        MimeBodyPart textPart = new MimeBodyPart();
        textPart.setText(textBody, "UTF-8");
        multipart.addBodyPart(textPart);
        MimeBodyPart htmlPart = new MimeBodyPart();
        htmlPart.setText(htmlBody, "UTF-8", "html");
        multipart.addBodyPart(htmlPart);
        return multipart;
    }
}
