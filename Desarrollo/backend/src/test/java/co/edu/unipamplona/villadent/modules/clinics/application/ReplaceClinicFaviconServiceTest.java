package co.edu.unipamplona.villadent.modules.clinics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicFaviconUploadException;
import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicFaviconException;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicFaviconStorage;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReplaceClinicFaviconServiceTest {

    private static final long CLINIC_ID = 7L;
    private static final String STORED_URL = "https://example.test/villadent/clinics/clinic-favicon.ico";

    private final ClinicRepository clinics = mock(ClinicRepository.class);
    private final ClinicFaviconStorage storage = mock(ClinicFaviconStorage.class);
    private final ReplaceClinicFaviconService service =
            new ReplaceClinicFaviconService(clinics, storage);

    @Test
    @DisplayName("The URL the storage returns is stored and answered")
    void storesTheUploadedUrl() {
        when(storage.store(any(), anyString())).thenReturn(STORED_URL);

        assertThat(service.replace(CLINIC_ID, ico())).isEqualTo(STORED_URL);
        verify(storage).store(any(), eq("image/x-icon"));
        verify(clinics).saveFaviconUrl(CLINIC_ID, STORED_URL);
    }

    @Test
    @DisplayName("An invalid image never reaches the storage nor the database")
    void invalidImageIsRejectedBeforeUploading() {
        assertThatThrownBy(() -> service.replace(CLINIC_ID, new byte[] {'%', 'P', 'D', 'F'}))
                .isInstanceOf(InvalidClinicFaviconException.class);

        verify(storage, never()).store(any(), anyString());
        verify(clinics, never()).saveFaviconUrl(anyLong(), anyString());
    }

    @Test
    @DisplayName("A storage failure answers CLINIC_FAVICON_UPLOAD_FAILED and keeps the old favicon")
    void storageFailureIsTranslated() {
        IllegalStateException failure = new IllegalStateException("Cloudinary is down");
        when(storage.store(any(), anyString())).thenThrow(failure);

        assertThatThrownBy(() -> service.replace(CLINIC_ID, ico()))
                .isInstanceOfSatisfying(ClinicFaviconUploadException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo("CLINIC_FAVICON_UPLOAD_FAILED");
                    assertThat(error.getDetail()).isEqualTo("No pudimos subir la imagen. Intenta de nuevo.");
                    assertThat(error.getStatus()).isEqualTo(502);
                    assertThat(error).hasCause(failure);
                });
        verify(clinics, never()).saveFaviconUrl(anyLong(), anyString());
    }

    @Test
    @DisplayName("Clearing the favicon writes a null URL and never touches the storage")
    void clearWritesNull() {
        service.clear(CLINIC_ID);

        verify(clinics).saveFaviconUrl(CLINIC_ID, null);
        verify(storage, never()).store(any(), anyString());
    }

    private static byte[] ico() {
        return new byte[] {0x00, 0x00, 0x01, 0x00};
    }
}
