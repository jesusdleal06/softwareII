package co.edu.unipamplona.villadent.modules.clinics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicWhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GetClinicWhatsAppCredentialsServiceTest {

    private static final long CLINIC_ID = 2L;

    private final ClinicRepository clinics = mock(ClinicRepository.class);
    private final CredentialCipher cipher = mock(CredentialCipher.class);
    private final GetClinicWhatsAppCredentialsService service =
            new GetClinicWhatsAppCredentialsService(clinics, cipher);

    @Test
    @DisplayName("The credentials are decrypted once and cached until invalidated")
    void cachesTheDecryptedCredentials() {
        when(clinics.findWhatsAppCredentials(CLINIC_ID)).thenReturn(Optional.of(stored()));
        when(cipher.decrypt(new byte[] {1, 2, 3})).thenReturn("secreto");

        ClinicWhatsAppCredentials first = service.forClinic(CLINIC_ID).orElseThrow();
        ClinicWhatsAppCredentials second = service.forClinic(CLINIC_ID).orElseThrow();

        assertThat(first.token()).isEqualTo("secreto");
        assertThat(second).isSameAs(first);
        verify(clinics, times(1)).findWhatsAppCredentials(CLINIC_ID);

        service.invalidate(CLINIC_ID);
        service.forClinic(CLINIC_ID);

        verify(clinics, times(2)).findWhatsAppCredentials(CLINIC_ID);
    }

    @Test
    @DisplayName("A clinic without credentials yields nothing")
    void emptyWhenNoRow() {
        when(clinics.findWhatsAppCredentials(CLINIC_ID)).thenReturn(Optional.empty());

        assertThat(service.forClinic(CLINIC_ID)).isEmpty();
        assertThat(service.forClinic(null)).isEmpty();
    }

    private static WhatsAppCredentials stored() {
        return new WhatsAppCredentials(
                "109900000000001", "573001234567", new byte[] {1, 2, 3},
                "recordatorio", "verificacion", "es", true);
    }
}
