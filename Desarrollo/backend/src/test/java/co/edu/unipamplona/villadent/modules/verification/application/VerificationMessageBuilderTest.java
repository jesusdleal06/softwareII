package co.edu.unipamplona.villadent.modules.verification.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VerificationMessageBuilderTest {

    @Test
    @DisplayName("CP-RF02-13: names the clinic short name in the verification message")
    void namesTheClinicShortName() {
        String text = VerificationMessageBuilder.whatsAppText("Demo", "Clínica Demo", "123456");

        assertThat(text).isEqualTo("Mi código de verificación de Demo es 123456");
    }

    @Test
    @DisplayName("CP-RF02-13: falls back to the clinic full name when the short name is blank")
    void fallsBackToTheFullName() {
        String text = VerificationMessageBuilder.whatsAppText("  ", "Clínica Demo", "123456");

        assertThat(text).isEqualTo("Mi código de verificación de Clínica Demo es 123456");
    }
}
