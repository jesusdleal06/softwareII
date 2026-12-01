package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClinicWhatsAppCredentialsTest {

    @Test
    @DisplayName("toString never prints the token")
    void tokenNotPrinted() {
        assertThat(new ClinicWhatsAppCredentials(1L, "123", "57300", "SECRET-TOKEN", "t", null, null, "es", true)
                .toString()).doesNotContain("SECRET-TOKEN");
    }
}
