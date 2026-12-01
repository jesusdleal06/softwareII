package co.edu.unipamplona.villadent.modules.clinics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicLogoUploadException;
import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicLogoException;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicLogoDarkStorage;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReplaceClinicLogoDarkServiceTest {

    private static final long CLINIC_ID = 7L;
    private static final String STORED_URL = "https://example.test/villadent/clinics/logo-dark.png";

    private final ClinicRepository clinics = mock(ClinicRepository.class);
    private final ClinicLogoDarkStorage storage = mock(ClinicLogoDarkStorage.class);
    private final ReplaceClinicLogoDarkService service =
            new ReplaceClinicLogoDarkService(clinics, storage);

    @Test
    @DisplayName("The URL the storage returns is stored in the dark logo column and answered")
    void storesTheUploadedUrl() {
        when(storage.store(any(), anyString())).thenReturn(STORED_URL);

        assertThat(service.replace(CLINIC_ID, png())).isEqualTo(STORED_URL);
        verify(storage).store(any(), eq("image/png"));
        verify(clinics).saveLogoDarkUrl(CLINIC_ID, STORED_URL);
    }

    @Test
    @DisplayName("An invalid image never reaches the storage nor the database")
    void invalidImageIsRejectedBeforeUploading() {
        assertThatThrownBy(() -> service.replace(CLINIC_ID, new byte[] {'%', 'P', 'D', 'F'}))
                .isInstanceOf(InvalidClinicLogoException.class);

        verify(storage, never()).store(any(), anyString());
        verify(clinics, never()).saveLogoDarkUrl(any(), anyString());
    }

    @Test
    @DisplayName("A storage failure answers CLINIC_LOGO_UPLOAD_FAILED and keeps the old dark logo")
    void storageFailureIsTranslated() {
        IllegalStateException failure = new IllegalStateException("Cloudinary is down");
        when(storage.store(any(), anyString())).thenThrow(failure);

        assertThatThrownBy(() -> service.replace(CLINIC_ID, png()))
                .isInstanceOfSatisfying(ClinicLogoUploadException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo("CLINIC_LOGO_UPLOAD_FAILED");
                    assertThat(error.getDetail()).isEqualTo("No pudimos subir la imagen. Intenta de nuevo.");
                    assertThat(error.getStatus()).isEqualTo(502);
                    assertThat(error).hasCause(failure);
                });
        verify(clinics, never()).saveLogoDarkUrl(any(), anyString());
    }

    @Test
    @DisplayName("Clearing the dark logo writes a null URL and never touches the storage")
    void clearWritesNull() {
        service.clear(CLINIC_ID);

        verify(clinics).saveLogoDarkUrl(CLINIC_ID, null);
        verify(storage, never()).store(any(), anyString());
    }

    private static byte[] png() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G'};
    }
}
