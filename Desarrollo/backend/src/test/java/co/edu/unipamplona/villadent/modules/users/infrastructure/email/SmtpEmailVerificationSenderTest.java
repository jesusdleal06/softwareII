package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationUrlProvider;
import co.edu.unipamplona.villadent.modules.users.infrastructure.clinics.EffectiveMailbox;
import co.edu.unipamplona.villadent.shared.email.CapturingJavaMailSenderFactory;
import co.edu.unipamplona.villadent.shared.email.EmailBrand;
import co.edu.unipamplona.villadent.shared.email.EmailDeliveryException;
import co.edu.unipamplona.villadent.shared.email.InlineImage;
import co.edu.unipamplona.villadent.shared.email.PlatformMailbox;
import co.edu.unipamplona.villadent.shared.email.SmtpEmailClient;
import jakarta.mail.internet.MimeMessage;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * S5: the confirmation link leaves through the clinic mailbox when it exists and through
 * the platform mailbox when it does not — the first auxiliary of a new clinic — and the
 * send fails with the email error when neither exists. The mail wears the clinic of the
 * account: its logo inline, its colors and its name.
 */
class SmtpEmailVerificationSenderTest {

    private static final long CLINIC_ID = 7L;

    private static final byte[] LOGO_BYTES = {9, 9, 9};

    private static final EmailBrand CLINIC_BRAND = EmailBrand.clinic(
            "Villadent",
            InlineImage.png(EmailBrand.LOGO_CONTENT_ID, LOGO_BYTES),
            "#0E7490",
            "#7C3AED");

    private static final ClinicEmailCredentials CLINIC_CREDENTIALS = new ClinicEmailCredentials(
            CLINIC_ID, "smtp.clinica.test", 587, "clinica@clinica.test", "clave-de-aplicacion",
            "citas@clinica.test", "Clínica", true);

    private static final PlatformMailbox PLATFORM = PlatformMailbox.from(
            "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto-de-aplicacion",
            "no-reply@agendapro.co", "AgendaPro");

    private static final PlatformMailbox NO_PLATFORM = PlatformMailbox.from(
            "smtp.gmail.com", 587, "", "", "", "AgendaPro");

    private final CapturingJavaMailSenderFactory transport = new CapturingJavaMailSenderFactory();

    private SmtpEmailVerificationSender sender(
            ClinicEmailCredentials clinicCredentials, PlatformMailbox platform) {
        GetClinicEmailCredentialsUseCase clinicMailboxes = new GetClinicEmailCredentialsUseCase() {
            @Override
            public Optional<ClinicEmailCredentials> forClinic(Long clinicId) {
                return clinicId != null && clinicId == CLINIC_ID
                        ? Optional.ofNullable(clinicCredentials)
                        : Optional.empty();
            }

            @Override
            public void invalidate(Long clinicId) {
                // Nothing is cached in this stub.
            }
        };
        EmailVerificationUrlProvider confirmationUrls =
                clinicId -> "http://localhost:4200/verificar-correo";
        return new SmtpEmailVerificationSender(
                new SmtpEmailClient(transport),
                new EffectiveMailbox(clinicMailboxes, platform),
                confirmationUrls,
                user -> CLINIC_BRAND);
    }

    private static User pendingAssistant() {
        return User.createPending(
                "Auxiliar Nueva", "auxiliar@nueva.test", "hash", Role.AUXILIAR, CLINIC_ID);
    }

    @Test
    @DisplayName("The link leaves through the clinic mailbox when the clinic has one")
    void usesTheClinicMailbox() throws Exception {
        sender(CLINIC_CREDENTIALS, PLATFORM).sendVerificationLink(pendingAssistant(), "token-1");

        assertThat(transport.count()).isEqualTo(1);
        MimeMessage message = transport.latestTo("auxiliar@nueva.test").orElseThrow();
        assertThat(message.getFrom()[0].toString()).contains("citas@clinica.test");
        assertThat(CapturingJavaMailSenderFactory.body(message))
                .contains("http://localhost:4200/verificar-correo?token=token-1");
    }

    @Test
    @DisplayName("Without a clinic mailbox the link leaves through the platform mailbox")
    void usesThePlatformMailbox() throws Exception {
        sender(null, PLATFORM).sendVerificationLink(pendingAssistant(), "token-2");

        assertThat(transport.count()).isEqualTo(1);
        MimeMessage message = transport.latestTo("auxiliar@nueva.test").orElseThrow();
        assertThat(message.getFrom()[0].toString()).contains("no-reply@agendapro.co");
        assertThat(CapturingJavaMailSenderFactory.body(message))
                .contains("http://localhost:4200/verificar-correo?token=token-2");
    }

    @Test
    @DisplayName("The mail carries a «Confirmar mi correo» button and the link written out as a fallback")
    void carriesAButtonAndAFallbackLink() throws Exception {
        sender(CLINIC_CREDENTIALS, PLATFORM).sendVerificationLink(pendingAssistant(), "token-html");

        MimeMessage message = transport.latestTo("auxiliar@nueva.test").orElseThrow();
        String host = "http://localhost:4200/verificar-correo?token=token-html";
        assertThat(CapturingJavaMailSenderFactory.html(message))
                .as("the button and the plain fallback link, so a broken button still works")
                .contains("Confirmar mi correo")
                .contains("Si el botón no funciona")
                .contains(host);
        // The plain alternative must keep the raw link for clients that render no HTML.
        assertThat(CapturingJavaMailSenderFactory.body(message)).contains(host);
    }

    @Test
    @DisplayName("The mail wears the clinic: its logo inline, its name and its colors")
    void wearsTheClinicIdentity() throws Exception {
        sender(CLINIC_CREDENTIALS, PLATFORM).sendVerificationLink(pendingAssistant(), "token-brand");

        MimeMessage message = transport.latestTo("auxiliar@nueva.test").orElseThrow();
        assertThat(CapturingJavaMailSenderFactory.html(message))
                .contains("cid:email-logo")
                .contains("Villadent")
                .as("the strong color of the clinic paints the button")
                .contains("#0e7490");
        assertThat(CapturingJavaMailSenderFactory.inlineImage(message, EmailBrand.LOGO_CONTENT_ID))
                .as("the clinic logo travels inside the message, not as a remote image")
                .isPresent()
                .get()
                .satisfies(bytes -> assertThat(bytes).isEqualTo(LOGO_BYTES));
    }

    @Test
    @DisplayName("With neither mailbox the send fails with the email exception and sends nothing")
    void failsWithoutAnyMailbox() {
        SmtpEmailVerificationSender sender = sender(null, NO_PLATFORM);

        ThrowingCallable send = () -> sender.sendVerificationLink(pendingAssistant(), "token-3");

        EmailDeliveryException error =
                catchThrowableOfType(EmailDeliveryException.class, send);
        assertThat(error).isNotNull();
        assertThat(error.getErrorCode()).isEqualTo("EMAIL_DELIVERY_FAILED");
        assertThat(error)
                .hasMessage("La clínica no tiene un buzón de correo activo. Intenta de nuevo en unos minutos.");
        assertThat(transport.count()).isZero();
    }
}
