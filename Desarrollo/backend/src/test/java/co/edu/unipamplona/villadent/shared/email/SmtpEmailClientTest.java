package co.edu.unipamplona.villadent.shared.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import jakarta.mail.Address;
import jakarta.mail.BodyPart;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * S4: the shared SMTP client builds one sender per send from the {@link EmailMailbox} it
 * receives, so two mailboxes can never send through each other's account and the platform
 * account travels through the same path as the mailbox of a clinic. No test opens a
 * socket: the sender is a fake that records the message.
 */
class SmtpEmailClientTest {

    private static final EmailMailbox CLINIC_MAILBOX = new EmailMailbox(
            "smtp.villadent.test", 587, "clinica@villadent.test", "abcd efgh ijkl mnop",
            "citas@villadent.test", "Villadent");

    private static final EmailMailbox PLATFORM_MAILBOX = new EmailMailbox(
            "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto-de-aplicacion",
            "no-reply@agendapro.co", "AgendaPro");

    @Test
    @DisplayName("A send uses the host, the port, the user and the secret of the mailbox")
    void usesTheMailboxItReceives() throws Exception {
        RecordingSenderFactory factory = new RecordingSenderFactory();
        SmtpEmailClient client = new SmtpEmailClient(factory);

        client.send(CLINIC_MAILBOX, "paciente@example.test", "Verifica tu cuenta", "Tu código es 123456.");

        JavaMailSenderImpl sender = factory.last();
        assertThat(sender.getHost()).isEqualTo("smtp.villadent.test");
        assertThat(sender.getPort()).isEqualTo(587);
        assertThat(sender.getUsername()).isEqualTo("clinica@villadent.test");
        assertThat(sender.getPassword()).isEqualTo("abcd efgh ijkl mnop");

        assertThat(factory.sent).hasSize(1);
        MimeMessage message = factory.sent.get(0);
        assertThat(addresses(message.getRecipients(Message.RecipientType.TO)))
                .isEqualTo("paciente@example.test");
        assertThat(message.getSubject()).isEqualTo("Verifica tu cuenta");
        assertThat(message.getContent()).isEqualTo("Tu código es 123456.");
        assertThat(((InternetAddress) message.getFrom()[0]).getAddress()).isEqualTo("citas@villadent.test");
        assertThat(((InternetAddress) message.getFrom()[0]).getPersonal()).contains("Villadent");
    }

    @Test
    @DisplayName("An HTML alternative travels as multipart/alternative with the plain text first")
    void sendsAnHtmlAlternative() throws Exception {
        RecordingSenderFactory factory = new RecordingSenderFactory();

        new SmtpEmailClient(factory).send(
                CLINIC_MAILBOX, "paciente@example.test", "Confirma tu correo", "Texto plano", "<p>HTML</p>");

        MimeMessage message = factory.sent.get(0);
        assertThat(message.getContent()).isInstanceOf(Multipart.class);
        Multipart multipart = (Multipart) message.getContent();
        assertThat(multipart.getCount()).isEqualTo(2);
        assertThat(partText(multipart, "text/plain")).isEqualTo("Texto plano");
        assertThat(partText(multipart, "text/html")).contains("<p>HTML</p>");
    }

    @Test
    @DisplayName("The platform mailbox sends with its own account and name")
    void sendsThroughThePlatformMailbox() throws Exception {
        RecordingSenderFactory factory = new RecordingSenderFactory();

        new SmtpEmailClient(factory).send(
                PLATFORM_MAILBOX, "auxiliar@nueva.test", "Verifica tu correo", "Cuerpo");

        assertThat(factory.last().getHost()).isEqualTo("smtp.gmail.com");
        assertThat(factory.last().getUsername()).isEqualTo("plataforma@agendapro.test");
        MimeMessage message = factory.sent.get(0);
        assertThat(((InternetAddress) message.getFrom()[0]).getAddress()).isEqualTo("no-reply@agendapro.co");
        assertThat(((InternetAddress) message.getFrom()[0]).getPersonal()).contains("AgendaPro");
    }

    @Test
    @DisplayName("A mailbox without a sender writes from its user")
    void fallsBackToTheUserAsSender() throws Exception {
        RecordingSenderFactory factory = new RecordingSenderFactory();
        EmailMailbox noSender = new EmailMailbox(
                "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto", "  ", null);

        new SmtpEmailClient(factory).send(noSender, "auxiliar@nueva.test", "Asunto", "Cuerpo");

        MimeMessage message = factory.sent.get(0);
        assertThat(((InternetAddress) message.getFrom()[0]).getAddress())
                .isEqualTo("plataforma@agendapro.test");
    }

    @Test
    @DisplayName("The sender is built with STARTTLS and explicit timeouts")
    void enablesStartTlsAndTimeouts() {
        JavaMailSenderImpl sender =
                (JavaMailSenderImpl) new SmtpJavaMailSenderFactory().forMailbox(CLINIC_MAILBOX);

        assertThat(sender.getJavaMailProperties())
                .containsEntry("mail.smtp.starttls.enable", "true")
                .containsEntry("mail.smtp.auth", "true")
                .containsEntry("mail.smtp.connectiontimeout", "5000")
                .containsEntry("mail.smtp.timeout", "10000")
                .containsEntry("mail.smtp.writetimeout", "10000");
        assertThat(sender.getDefaultEncoding()).isEqualTo("UTF-8");
    }

    @Test
    @DisplayName("A transport failure becomes the email exception, with its code and Spanish message")
    void translatesATransportFailure() {
        SmtpEmailClient client = new SmtpEmailClient(mailbox -> failingSender());

        EmailDeliveryException error = catchThrowableOfType(
                EmailDeliveryException.class,
                () -> client.send(CLINIC_MAILBOX, "paciente@example.test", "Asunto", "Cuerpo"));

        assertThat(error).isNotNull();
        assertThat(error.getErrorCode()).isEqualTo("EMAIL_DELIVERY_FAILED");
        assertThat(error).hasMessage("No se pudo enviar el correo. Intenta de nuevo.");
    }

    private static String addresses(Address[] addresses) {
        return String.join(",", java.util.Arrays.stream(addresses).map(Address::toString).toList());
    }

    private static String partText(Multipart multipart, String mimeType) throws Exception {
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart part = multipart.getBodyPart(i);
            if (part.isMimeType(mimeType)) {
                return String.valueOf(part.getContent());
            }
        }
        return "";
    }

    /** Builds a real sender, so the message is a real {@link MimeMessage}, but never connects. */
    private static final class RecordingSenderFactory implements JavaMailSenderFactory {

        private final List<MimeMessage> sent = new ArrayList<>();
        private JavaMailSenderImpl last;

        @Override
        public JavaMailSender forMailbox(EmailMailbox mailbox) {
            last = new JavaMailSenderImpl() {
                @Override
                public void send(MimeMessage mimeMessage) {
                    try {
                        mimeMessage.saveChanges();
                    } catch (jakarta.mail.MessagingException exception) {
                        throw new MailSendException("cannot save", exception);
                    }
                    sent.add(mimeMessage);
                }
            };
            last.setHost(mailbox.host());
            last.setPort(mailbox.port());
            last.setUsername(mailbox.user());
            last.setPassword(mailbox.password());
            return last;
        }

        JavaMailSenderImpl last() {
            return last;
        }
    }

    private static JavaMailSender failingSender() {
        return new JavaMailSenderImpl() {
            @Override
            public void send(MimeMessage mimeMessage) {
                throw new MailSendException("delivery failed");
            }
        };
    }
}
