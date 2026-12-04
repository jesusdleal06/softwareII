package co.edu.unipamplona.villadent.shared.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The layout of every transactional mail: the brand paints the header, the top border,
 * the button and the note, and the logo travels inline.
 */
class BrandedEmailTest {

    private static final InlineImage LOGO =
            InlineImage.png(EmailBrand.LOGO_CONTENT_ID, new byte[] {1, 2, 3});

    @Test
    @DisplayName("The clinic logo goes alone in the header and the clinic paints the mail")
    void clinicWearsItsLogoAndColors() {
        EmailBrand brand = EmailBrand.clinic("Villadent", LOGO, "#0E7490", "#7C3AED");

        String html = BrandedEmail.html(
                brand, "Confirma tu correo.", BrandedEmail.note(brand, "Vence en 24 horas."));

        assertThat(html)
                .contains("cid:email-logo")
                .contains("height:52px")
                .contains("#0e7490")
                .contains("#7c3aed")
                .contains("Villadent · Enviado con AgendaPro")
                .doesNotContain("AgendaPro</span>");
    }

    @Test
    @DisplayName("Without a logo the header shows the name of the brand")
    void headerFallsBackToTheName() {
        String html = BrandedEmail.html(EmailBrand.clinic("Villadent", null, null, null), "x", "");

        assertThat(html).contains("Villadent").doesNotContain("cid:email-logo");
    }

    @Test
    @DisplayName("AgendaPro shows its icon with its name and keeps the black and white palette")
    void platformWearsItsIconAndName() {
        String html = BrandedEmail.html(EmailBrand.agendapro(), "x", "");

        assertThat(html)
                .contains("cid:email-logo")
                .contains("AgendaPro</span>")
                .contains("#171717")
                .contains("AgendaPro · Agenda y citas para clínicas");
    }

    @Test
    @DisplayName("The button and the fallback link carry the strong color of the brand")
    void actionsUseThePrimaryColor() {
        EmailBrand brand = EmailBrand.clinic("Clínica", null, "#0E7490", null);

        assertThat(BrandedEmail.button(brand, "Confirmar mi correo", "https://x.test/?token=1"))
                .as("the button paints the primary and keeps the text readable")
                .contains("bgcolor=\"#0e7490\"")
                .contains("color:#ffffff")
                .contains("Confirmar mi correo");
        assertThat(BrandedEmail.fallbackLink(brand, "https://x.test/?token=1"))
                .contains("color:#0e7490");
        assertThat(BrandedEmail.note(brand, "Vence en 24 horas."))
                .contains("background-color:#f4f4f4")
                .contains("border-left:3px solid #0e7490");
    }

    @Test
    @DisplayName("A name typed by an operator cannot inject markup into the header")
    void escapesTheName() {
        String html = BrandedEmail.html(
                EmailBrand.clinic("Clínica <script>alert(1)</script>", null, null, null), "x", "");

        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;");
    }
}
