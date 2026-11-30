package co.edu.unipamplona.villadent.shared.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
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
 * S4: the shared SMTP client builds one sender per send from the credentials of the
 * clinic that asked for it, so two clinics can never send through each other's
 * mailbox. No test opens a socket: the sender is a fake that records the message.
 */
class SmtpEmailClientTest {

    private static final ClinicEmailCredentials CREDENTIALS = new ClinicEmailCredentials(
            7L, "smtp.villadent.test", 587, "clinica@villadent.test", "abcd efgh ijkl mnop",
            "citas@villadent.test", "Villadent", true);

    @Test
    @DisplayName("A send uses the host, the port, the user and the secret of the clinic")
    void usesTheCredentialsOfTheClinic() throws Exception {
        RecordingSenderFactory factory = new RecordingSenderFactory();
        SmtpEmailClient client = new SmtpEmailClient(factory);

        client.send(CREDENTIALS, "paciente@example.test", "Verifica tu cuenta", "Tu código es 123456.");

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
    @DisplayName("The sender of the clinic is built with STARTTLS and explicit timeouts")
    void enablesStartTlsAndTimeouts() {
        JavaMailSenderImpl sender =
                (JavaMailSenderImpl) new SmtpJavaMailSenderFactory().forCredentials(CREDENTIALS);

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
        SmtpEmailClient client = new SmtpEmailClient(credentials -> failingSender());

        EmailDeliveryException error = catchThrowableOfType(
                EmailDeliveryException.class,
                () -> client.send(CREDENTIALS, "paciente@example.test", "Asunto", "Cuerpo"));

        assertThat(error).isNotNull();
        assertThat(error.getErrorCode()).isEqualTo("EMAIL_DELIVERY_FAILED");
        assertThat(error).hasMessage("No se pudo enviar el correo. Intenta de nuevo.");
    }

    private static String addresses(Address[] addresses) {
        return String.join(",", java.util.Arrays.stream(addresses).map(Address::toString).toList());
    }

    /** Builds a real sender, so the message is a real {@link MimeMessage}, but never connects. */
    private static final class RecordingSenderFactory implements JavaMailSenderFactory {

        private final List<MimeMessage> sent = new ArrayList<>();
        private JavaMailSenderImpl last;

        @Override
        public JavaMailSender forCredentials(ClinicEmailCredentials credentials) {
            last = new JavaMailSenderImpl() {
                @Override
                public void send(MimeMessage mimeMessage) {
                    sent.add(mimeMessage);
                }
            };
            last.setHost(credentials.host());
            last.setPort(credentials.port());
            last.setUsername(credentials.user());
            last.setPassword(credentials.secret());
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
