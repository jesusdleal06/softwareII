package co.edu.unipamplona.villadent.modules.clinics.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicFaviconTooLargeException;
import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicFaviconException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicFavicon;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The tab icon the auxiliary uploads is recognized by its magic bytes, never by its name. */
class ClinicFaviconTest {

    private static final int MAX_BYTES = 1024 * 1024;

    @Test
    @DisplayName("PNG and ICO favicons are accepted with their content type")
    void acceptsPngAndIco() {
        assertThat(ClinicFavicon.of(png(8)).contentType()).isEqualTo("image/png");
        assertThat(ClinicFavicon.of(ico(8)).contentType()).isEqualTo("image/x-icon");
    }

    @Test
    @DisplayName("A PDF is rejected with INVALID_CLINIC_FAVICON")
    void rejectsPdfBytes() {
        assertThatThrownBy(() -> ClinicFavicon.of(new byte[] {'%', 'P', 'D', 'F'}))
                .isInstanceOfSatisfying(InvalidClinicFaviconException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo("INVALID_CLINIC_FAVICON");
                    assertThat(error.getDetail()).isEqualTo("La imagen debe ser PNG o ICO.");
                    assertThat(error.getStatus()).isEqualTo(400);
                });
    }

    @Test
    @DisplayName("An empty or missing file is not a favicon")
    void rejectsEmptyBytes() {
        assertThatThrownBy(() -> ClinicFavicon.of(new byte[0]))
                .isInstanceOfSatisfying(InvalidClinicFaviconException.class,
                        error -> assertThat(error.getDetail()).isEqualTo("La imagen debe ser PNG o ICO."));
        assertThatThrownBy(() -> ClinicFavicon.of(null))
                .isInstanceOfSatisfying(InvalidClinicFaviconException.class,
                        error -> assertThat(error.getDetail()).isEqualTo("La imagen debe ser PNG o ICO."));
    }

    @Test
    @DisplayName("A favicon one byte over 1 MiB is rejected with CLINIC_FAVICON_TOO_LARGE")
    void rejectsOneByteOverTheLimit() {
        assertThatThrownBy(() -> ClinicFavicon.of(ico(MAX_BYTES + 1)))
                .isInstanceOfSatisfying(ClinicFaviconTooLargeException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo("CLINIC_FAVICON_TOO_LARGE");
                    assertThat(error.getDetail()).isEqualTo("La imagen no puede superar 1 MB.");
                    assertThat(error.getStatus()).isEqualTo(400);
                });
    }

    @Test
    @DisplayName("A favicon of exactly 1 MiB is accepted")
    void acceptsTheSizeBoundary() {
        ClinicFavicon favicon = ClinicFavicon.of(png(MAX_BYTES));

        assertThat(favicon.contentType()).isEqualTo("image/png");
        assertThat(favicon.bytes()).hasSize(MAX_BYTES);
    }

    private static byte[] png(int size) {
        byte[] data = new byte[Math.max(size, 4)];
        data[0] = (byte) 0x89;
        data[1] = 'P';
        data[2] = 'N';
        data[3] = 'G';
        return data;
    }

    private static byte[] ico(int size) {
        byte[] data = new byte[Math.max(size, 4)];
        data[2] = 0x01;
        return data;
    }
}
