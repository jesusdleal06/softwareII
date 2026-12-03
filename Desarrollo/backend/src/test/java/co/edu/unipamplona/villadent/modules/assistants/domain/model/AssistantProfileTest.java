package co.edu.unipamplona.villadent.modules.assistants.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssistantProfileTest {

    @Test
    @DisplayName("CP-RF11-14: requires first name and first surname")
    void requiredNames() {
        assertThatThrownBy(() -> profile(" ", "Peña", "Descripción", "Recepcionista"))
                .hasMessage("El primer nombre es obligatorio.");
        assertThatThrownBy(() -> profile("Laura", null, "Descripción", "Recepcionista"))
                .hasMessage("El primer apellido es obligatorio.");
    }

    @Test
    @DisplayName("CP-RF11-14: requires a description and limits it to 500 characters")
    void description() {
        assertThatThrownBy(() -> profile("Laura", "Peña", " ", "Recepcionista"))
                .hasMessage("La descripción es obligatoria.");
        assertThatThrownBy(() -> profile("Laura", "Peña", "x".repeat(501), "Recepcionista"))
                .hasMessage("La descripción no puede superar 500 caracteres.");
        assertThat(profile("Laura", "Peña", "x".repeat(500), "Recepcionista").profile().description()).hasSize(500);
    }

    @Test
    @DisplayName("CP-RF11-14: requires a position and limits it to 80 characters")
    void position() {
        assertThatThrownBy(() -> profile("Laura", "Peña", "Descripción", " "))
                .hasMessage("El cargo es obligatorio.");
        assertThatThrownBy(() -> profile("Laura", "Peña", "Descripción", null))
                .hasMessage("El cargo es obligatorio.");
        assertThatThrownBy(() -> profile("Laura", "Peña", "Descripción", "x".repeat(81)))
                .hasMessage("El cargo no puede superar 80 caracteres.");
        assertThat(profile("Laura", "Peña", "Descripción", "x".repeat(80)).profile().position()).hasSize(80);
        assertThat(profile("Laura", "Peña", "Descripción", "  Recepcionista ").profile().position())
                .isEqualTo("Recepcionista");
    }

    @Test
    @DisplayName("CP-RF11-14: a new assistant starts as «Auxiliar administrativa» and keeps her position")
    void defaultPosition() {
        var assistant = Assistant.create("Ana María Pérez Ruiz", null);

        assertThat(assistant.profile().position()).isEqualTo("Auxiliar administrativa");
        assertThat(AssistantProfile.DEFAULT_POSITION).isEqualTo("Auxiliar administrativa");
        assertThat(assistant.changeIdentity("Laura Peña Ortiz").profile().position())
                .isEqualTo("Auxiliar administrativa");

        var custom = profile("Laura", "Peña", "Descripción", "Recepcionista");
        assertThat(custom.changeIdentity("Laura Peña Ortiz").profile().position()).isEqualTo("Recepcionista");
        assertThat(custom.replacePhoto("https://example.test/photo", "photo-id").profile().position())
                .isEqualTo("Recepcionista");
    }

    @Test
    @DisplayName("CP-RF11-14: joins only the present name parts without double spaces")
    void fullName() {
        var assistant = profile(" Laura ", " Peña ", "Descripción", "Recepcionista");

        assertThat(assistant.profile().fullName()).isEqualTo("Laura Peña");
        assertThat(assistant.profile().secondName()).isNull();
        assertThat(assistant.profile().secondSurname()).isNull();

        var complete = assistant.updateProfile("Laura", "María", "Peña", "Ortiz", "Recepcionista", "Descripción");
        assertThat(complete.profile().fullName()).isEqualTo("Laura María Peña Ortiz");

        var padded = complete.updateProfile(" Laura ", "  María   del  Carmen ", " Peña ", " Ortiz ", "Recepcionista",
                "Descripción");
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

    private Assistant profile(String firstName, String surname, String description, String position) {
        return Assistant.create("Nombre anterior", null)
                .updateProfile(firstName, " ", surname, null, position, description);
    }
}
