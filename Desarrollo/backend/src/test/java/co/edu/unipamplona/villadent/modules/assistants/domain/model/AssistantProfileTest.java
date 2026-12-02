package co.edu.unipamplona.villadent.modules.assistants.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssistantProfileTest {

    @Test
    @DisplayName("CP-RF11-14: requires first name and first surname")
    void requiredNames() {
        assertThatThrownBy(() -> profile(" ", "Peña", "Descripción"))
                .hasMessage("El primer nombre es obligatorio.");
        assertThatThrownBy(() -> profile("Laura", null, "Descripción"))
                .hasMessage("El primer apellido es obligatorio.");
    }

    @Test
    @DisplayName("CP-RF11-14: requires a description and limits it to 500 characters")
    void description() {
        assertThatThrownBy(() -> profile("Laura", "Peña", " "))
                .hasMessage("La descripción es obligatoria.");
        assertThatThrownBy(() -> profile("Laura", "Peña", "x".repeat(501)))
                .hasMessage("La descripción no puede superar 500 caracteres.");
        assertThat(profile("Laura", "Peña", "x".repeat(500)).profile().description()).hasSize(500);
    }

    @Test
    @DisplayName("CP-RF11-14: joins only the present name parts without double spaces")
    void fullName() {
        var assistant = profile(" Laura ", " Peña ", "Descripción");

        assertThat(assistant.profile().fullName()).isEqualTo("Laura Peña");
        assertThat(assistant.profile().secondName()).isNull();
        assertThat(assistant.profile().secondSurname()).isNull();

        var complete = assistant.updateProfile("Laura", "María", "Peña", "Ortiz", "Descripción");
        assertThat(complete.profile().fullName()).isEqualTo("Laura María Peña Ortiz");

        var padded = complete.updateProfile(" Laura ", "  María   del  Carmen ", " Peña ", " Ortiz ", "Descripción");
        assertThat(padded.profile().fullName()).isEqualTo("Laura María del Carmen Peña Ortiz");
    }

    @Test
    @DisplayName("CP-RF11-14: creates the profile from the account name and keeps a literal Dra. token")
    void fromLegacyName() {
        var assistant = Assistant.create("Ana María Pérez Ruiz", null);

        assertThat(assistant.name()).isEqualTo("Ana María Pérez Ruiz");
        assertThat(assistant.profile().firstName()).isEqualTo("Ana");
        assertThat(assistant.profile().secondName()).isEqualTo("María");
        assertThat(assistant.profile().firstSurname()).isEqualTo("Pérez");
        assertThat(assistant.profile().secondSurname()).isEqualTo("Ruiz");
        // Unlike a dentist, an assistant never carries the prefix, so nothing is stripped.
        assertThat(Assistant.create("Dra. Laura Villamizar", null).profile().firstName()).isEqualTo("Dra.");
    }

    private Assistant profile(String firstName, String surname, String description) {
        return Assistant.create("Nombre anterior", null)
                .updateProfile(firstName, " ", surname, null, description);
    }
}
