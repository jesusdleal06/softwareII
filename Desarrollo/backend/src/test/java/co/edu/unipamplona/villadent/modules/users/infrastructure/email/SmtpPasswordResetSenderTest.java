package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.infrastructure.clinics.EffectiveMailbox;
import co.edu.unipamplona.villadent.shared.email.CapturingJavaMailSenderFactory;
import co.edu.unipamplona.villadent.shared.email.EmailBrand;
import co.edu.unipamplona.villadent.shared.email.PlatformMailbox;
import co.edu.unipamplona.villadent.shared.email.SmtpEmailClient;
import jakarta.mail.internet.MimeMessage;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The reset mail of the platform administrator —the account without a clinic— wears
 * AgendaPro in black and white: its icon inline, its name, and no clinic color.
 */
class SmtpPasswordResetSenderTest {

    private static final long CLINIC_ID = 7L;

    private static final PlatformMailbox PLATFORM = PlatformMailbox.from(
            "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto-de-aplicacion",
            "no-reply@agendapro.co", "AgendaPro");

    private static final String RESET_URL = "http://localhost:4200/restablecer-contrasena";

    private final CapturingJavaMailSenderFactory transport = new CapturingJavaMailSenderFactory();

    private SmtpPasswordResetSender sender(EmailBrand brand) {
        GetClinicEmailCredentialsUseCase clinicMailboxes = new GetClinicEmailCredentialsUseCase() {
            @Override
            public Optional<ClinicEmailCredentials> forClinic(Long clinicId) {
                return Optional.empty();
            }

            @Override
            public void invalidate(Long clinicId) {
                // Nothing is cached in this stub.
            }
        };
        return new SmtpPasswordResetSender(
                new SmtpEmailClient(transport),
                new EffectiveMailbox(clinicMailboxes, PLATFORM),
                RESET_URL,
                user -> brand);
    }

    private static User platformAdmin() {
        return User.createPending(
                "Administrador de plataforma",
                "admin@agendapro.test",
                "hash",
                Role.PLATAFORMA,
                null);
    }

    @Test
    @DisplayName("The reset mail of the platform carries the button, the fallback link and black and white")
    void carriesThePlatformBody() throws Exception {
        sender(EmailBrand.agendapro()).sendResetLink(platformAdmin(), "token-1");

        MimeMessage message = transport.latestTo("admin@agendapro.test").orElseThrow();
        String link = RESET_URL + "?token=token-1";
        assertThat(CapturingJavaMailSenderFactory.html(message))
                .contains("Restablecer mi contraseña")
                .contains("Si el botón no funciona")
                .contains(link)
                .contains("AgendaPro")
                .contains("cid:email-logo")
                .as("AgendaPro wears the ink, never a clinic color")
                .contains("#171717")
                .doesNotContain("#228479");
        assertThat(CapturingJavaMailSenderFactory.body(message))
                .as("the plain alternative keeps the raw link for clients that render no HTML")
                .contains(link);
        assertThat(CapturingJavaMailSenderFactory.inlineImage(message, EmailBrand.LOGO_CONTENT_ID))
                .as("the app icon travels inside the message, so it shows without a remote image")
                .isPresent();
    }

    @Test
    @DisplayName("The reset mail of the clinic wears the clinic colors")
    void carriesTheClinicBody() throws Exception {
        EmailBrand clinic = EmailBrand.clinic("Villadent", null, "#0E7490", null);
        User assistant = User.createPending(
                "Auxiliar", "auxiliar@villadent.test", "hash", Role.AUXILIAR, CLINIC_ID);

        sender(clinic).sendResetLink(assistant, "token-2");

        MimeMessage message = transport.latestTo("auxiliar@villadent.test").orElseThrow();
        assertThat(CapturingJavaMailSenderFactory.html(message))
                .contains("Villadent")
                .contains("#0e7490")
                .contains("Villadent · Enviado con AgendaPro");
    }
}
