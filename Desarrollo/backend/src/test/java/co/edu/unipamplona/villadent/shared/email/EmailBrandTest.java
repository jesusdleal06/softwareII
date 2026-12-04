package co.edu.unipamplona.villadent.shared.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The identity of a mail: AgendaPro in black and white for the platform, and the colours
 * of the clinic when they are legible. The rules copy the frontend's clinic branding
 * (WCAG AA 4.5 against white or the ink), so a mail never paints a button nobody reads.
 */
class EmailBrandTest {

    @Test
    @DisplayName("AgendaPro wears black and white, its app icon and its name")
    void platformIsBlackAndWhite() {
        EmailBrand brand = EmailBrand.agendapro();

        assertThat(brand.name()).isEqualTo("AgendaPro");
        assertThat(brand.platform()).isTrue();
        assertThat(brand.primary()).isEqualTo("#171717");
        assertThat(brand.primaryForeground()).isEqualTo("#ffffff");
        assertThat(brand.accent()).isEqualTo("#f4f4f4");
        assertThat(brand.accentForeground()).isEqualTo(EmailBrand.INK);
        assertThat(brand.logo()).isNotNull();
        assertThat(brand.logo().contentId()).isEqualTo(EmailBrand.LOGO_CONTENT_ID);
        assertThat(brand.inlineImages()).hasSize(1);
    }

    @Test
    @DisplayName("A clinic keeps a color that clears AA against white, with white text on it")
    void clinicKeepsALegiblePrimary() {
        EmailBrand brand = EmailBrand.clinic("Villadent", null, "#0E7490", null);

        assertThat(brand.primary()).isEqualTo("#0e7490");
        assertThat(brand.primaryForeground()).isEqualTo("#ffffff");
        assertThat(brand.platform()).isFalse();
        assertThat(brand.inlineImages()).isEmpty();
    }

    @Test
    @DisplayName("A pale color the button cannot carry falls back to the ink")
    void clinicRejectsAPalePrimary() {
        EmailBrand brand = EmailBrand.clinic("Villadent", null, "#fde68a", null);

        assertThat(brand.primary()).isEqualTo(EmailBrand.INK);
        assertThat(brand.primaryForeground()).isEqualTo("#ffffff");
    }

    @Test
    @DisplayName("The accent is a surface: it keeps the ink or the white that reads on it")
    void clinicAccentPicksItsForeground() {
        assertThat(EmailBrand.clinic("Clínica", null, null, "#0E7490").accent())
                .isEqualTo("#0e7490");
        assertThat(EmailBrand.clinic("Clínica", null, null, "#0E7490").accentForeground())
                .isEqualTo("#ffffff");
        assertThat(EmailBrand.clinic("Clínica", null, null, "#fde68a").accent())
                .isEqualTo("#fde68a");
        assertThat(EmailBrand.clinic("Clínica", null, null, "#fde68a").accentForeground())
                .isEqualTo(EmailBrand.INK);
    }

    @Test
    @DisplayName("A color the clinic never set, or one that is not a color, keeps the neutral palette")
    void clinicWithoutColorsKeepsTheNeutrals() {
        EmailBrand brand = EmailBrand.clinic("Clínica", null, null, "azul");

        assertThat(brand.primary()).isEqualTo(EmailBrand.INK);
        assertThat(brand.accent()).isEqualTo("#f4f4f4");
        assertThat(brand.accentForeground()).isEqualTo(EmailBrand.INK);
    }
}
