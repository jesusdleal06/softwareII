package co.edu.unipamplona.villadent.modules.clinics.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicLogoTooLargeException;
import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicLogoException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicLogo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The logo the auxiliary uploads is recognized by its magic bytes, never by its name. */
class ClinicLogoTest {

    private static final int MAX_BYTES = 5 * 1024 * 1024;

    @Test
    @DisplayName("JPEG, PNG and WebP logos are accepted with their content type")
    void acceptsTheSupportedFormats() {
        assertThat(ClinicLogo.of(jpeg(4)).contentType()).isEqualTo("image/jpeg");
        assertThat(ClinicLogo.of(png(8)).contentType()).isEqualTo("image/png");
        assertThat(ClinicLogo.of(webp(16)).contentType()).isEqualTo("image/webp");
    }

    @Test
    @DisplayName("A PDF disguised as an image is rejected with INVALID_CLINIC_LOGO")
    void rejectsPdfBytes() {
        assertThatThrownBy(() -> ClinicLogo.of(new byte[] {'%', 'P', 'D', 'F'}))
                .isInstanceOfSatisfying(InvalidClinicLogoException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo("INVALID_CLINIC_LOGO");
                    assertThat(error.getDetail()).isEqualTo("La imagen debe ser JPG, PNG o WebP.");
                    assertThat(error.getStatus()).isEqualTo(400);
                });
    }

    @Test
    @DisplayName("An empty or missing file is not a logo")
    void rejectsEmptyBytes() {
        assertThatThrownBy(() -> ClinicLogo.of(new byte[0]))
                .isInstanceOfSatisfying(InvalidClinicLogoException.class,
                        error -> assertThat(error.getDetail()).isEqualTo("La imagen debe ser JPG, PNG o WebP."));
        assertThatThrownBy(() -> ClinicLogo.of(null))
                .isInstanceOfSatisfying(InvalidClinicLogoException.class,
                        error -> assertThat(error.getDetail()).isEqualTo("La imagen debe ser JPG, PNG o WebP."));
    }

    @Test
    @DisplayName("A logo one byte over 5 MiB is rejected with CLINIC_LOGO_TOO_LARGE")
    void rejectsOneByteOverTheLimit() {
        assertThatThrownBy(() -> ClinicLogo.of(png(MAX_BYTES + 1)))
                .isInstanceOfSatisfying(ClinicLogoTooLargeException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo("CLINIC_LOGO_TOO_LARGE");
                    assertThat(error.getDetail()).isEqualTo("La imagen no puede superar 5 MB.");
                    assertThat(error.getStatus()).isEqualTo(400);
                });
    }

    @Test
    @DisplayName("A logo of exactly 5 MiB is accepted")
    void acceptsTheSizeBoundary() {
        ClinicLogo logo = ClinicLogo.of(png(MAX_BYTES));

        assertThat(logo.contentType()).isEqualTo("image/png");
        assertThat(logo.bytes()).hasSize(MAX_BYTES);
    }

    private static byte[] jpeg(int size) {
        byte[] data = new byte[size];
        data[0] = (byte) 0xff;
        data[1] = (byte) 0xd8;
        data[2] = (byte) 0xff;
        return data;
    }

    private static byte[] png(int size) {
        byte[] data = new byte[Math.max(size, 4)];
        data[0] = (byte) 0x89;
        data[1] = 'P';
        data[2] = 'N';
        data[3] = 'G';
        return data;
    }

    private static byte[] webp(int size) {
        byte[] data = new byte[Math.max(size, 12)];
        data[0] = 'R';
        data[1] = 'I';
        data[2] = 'F';
        data[3] = 'F';
        data[8] = 'W';
        data[9] = 'E';
        data[10] = 'B';
        data[11] = 'P';
        return data;
    }
}
