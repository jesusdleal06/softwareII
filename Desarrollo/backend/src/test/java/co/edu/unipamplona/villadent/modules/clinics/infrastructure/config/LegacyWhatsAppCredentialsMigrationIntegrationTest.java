package co.edu.unipamplona.villadent.modules.clinics.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false",
        "app.whatsapp.token=legacy-token",
        "app.whatsapp.phone-number-id=999000111",
        "app.whatsapp.business-number=12345678901234567890123456789012345678901234567890",
        "app.whatsapp.template-name=recordatorio"
})
class LegacyWhatsAppCredentialsMigrationIntegrationTest {

    @Autowired
    private JdbcTemplate db;

    @Test
    @DisplayName("A legacy business number longer than its column does not crash startup")
    void aBusinessNumberLongerThanTheColumnDoesNotCrashStartup() {
        Long migrated = db.queryForObject(
                "select count(*) from credenciales_whatsapp where phone_number_id = ?",
                Long.class,
                "999000111");

        assertThat(migrated).isZero();
    }
}
