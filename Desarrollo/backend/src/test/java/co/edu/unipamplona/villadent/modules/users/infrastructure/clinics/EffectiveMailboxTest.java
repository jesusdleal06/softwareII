package co.edu.unipamplona.villadent.modules.users.infrastructure.clinics;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.shared.email.EmailMailbox;
import co.edu.unipamplona.villadent.shared.email.PlatformMailbox;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * S4/S5: one place decides which mailbox writes for a clinic — the mailbox of the clinic
 * when it is active, otherwise the mailbox of the platform, otherwise none.
 */
class EffectiveMailboxTest {

    private static final long CLINIC_ID = 7L;

    private static final ClinicEmailCredentials CLINIC_CREDENTIALS = new ClinicEmailCredentials(
            CLINIC_ID, "smtp.clinica.test", 587, "clinica@clinica.test", "clave-de-aplicacion",
            "citas@clinica.test", "Clínica", true);

    private static final PlatformMailbox PLATFORM = PlatformMailbox.from(
            "smtp.gmail.com", 587, "plataforma@agendapro.test", "secreto-de-aplicacion",
            "no-reply@agendapro.co", "AgendaPro");

    private static final PlatformMailbox NO_PLATFORM = PlatformMailbox.from(
            "smtp.gmail.com", 587, "", "", "", "AgendaPro");

    private static EffectiveMailbox withMailbox(
            ClinicEmailCredentials credentials, PlatformMailbox platform) {
        Map<Long, ClinicEmailCredentials> stored = new HashMap<>();
        if (credentials != null) {
            stored.put(CLINIC_ID, credentials);
        }
        GetClinicEmailCredentialsUseCase clinicMailboxes = new GetClinicEmailCredentialsUseCase() {
            @Override
            public Optional<ClinicEmailCredentials> forClinic(Long clinicId) {
                return Optional.ofNullable(stored.get(clinicId));
            }

            @Override
            public void invalidate(Long clinicId) {
                stored.remove(clinicId);
            }
        };
        return new EffectiveMailbox(clinicMailboxes, platform);
    }

    @Test
    @DisplayName("An active clinic mailbox wins over the platform mailbox")
    void theClinicMailboxWins() {
        Optional<EmailMailbox> mailbox =
                withMailbox(CLINIC_CREDENTIALS, PLATFORM).forClinic(CLINIC_ID);

        assertThat(mailbox).contains(new EmailMailbox(
                "smtp.clinica.test", 587, "clinica@clinica.test", "clave-de-aplicacion",
                "citas@clinica.test", "Clínica"));
    }

    @Test
    @DisplayName("Without a clinic mailbox the platform mailbox writes")
    void thePlatformMailboxIsTheFallback() {
        EffectiveMailbox mailboxes = withMailbox(null, PLATFORM);

        assertThat(mailboxes.forClinic(CLINIC_ID)).contains(PLATFORM.mailbox().orElseThrow());
        assertThat(mailboxes.hasMailbox(CLINIC_ID)).isTrue();
    }

    @Test
    @DisplayName("A clinic mailbox the platform turned off does not count")
    void anInactiveClinicMailboxDoesNotCount() {
        ClinicEmailCredentials inactive = new ClinicEmailCredentials(
                CLINIC_ID, "smtp.clinica.test", 587, "clinica@clinica.test", "clave-de-aplicacion",
                "citas@clinica.test", "Clínica", false);

        assertThat(withMailbox(inactive, NO_PLATFORM).forClinic(CLINIC_ID)).isEmpty();
    }

    @Test
    @DisplayName("With neither mailbox there is no mailbox")
    void noMailboxAtAll() {
        EffectiveMailbox mailboxes = withMailbox(null, NO_PLATFORM);

        assertThat(mailboxes.forClinic(CLINIC_ID)).isEmpty();
        assertThat(mailboxes.hasMailbox(CLINIC_ID)).isFalse();
    }

    @Test
    @DisplayName("Work without a clinic can only use the platform mailbox")
    void workWithoutAClinicUsesThePlatformMailbox() {
        EffectiveMailbox mailboxes = withMailbox(CLINIC_CREDENTIALS, PLATFORM);

        assertThat(mailboxes.forClinic(null)).contains(PLATFORM.mailbox().orElseThrow());
        assertThat(withMailbox(CLINIC_CREDENTIALS, NO_PLATFORM).forClinic(null)).isEmpty();
    }
}
