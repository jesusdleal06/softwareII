package co.edu.unipamplona.villadent.modules.users.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.reminders.scheduler.enabled=false",
        "BOOTSTRAP_ADMIN_EMAIL=probe@example.test",
        "BOOTSTRAP_ADMIN_PASSWORD=probe-password-123456"
})
class BootstrapAdminStartupIntegrationTest {

    @Autowired
    private JdbcTemplate db;

    @Autowired
    private BootstrapAdminRunner runner;

    @Test
    @DisplayName("The application starts and creates the first auxiliar of clinic 1")
    void bootstrapsClinicAdmin() {
        assertThat(db.queryForObject(
                "SELECT id_clinica FROM usuarios WHERE correo = 'probe@example.test'", Long.class))
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("A restart keeps the clinic 1 admin and does not insert it again")
    void restartDoesNotCrashNorDuplicate() throws Exception {
        runner.run(new DefaultApplicationArguments(new String[0]));

        assertThat(db.queryForObject(
                "SELECT count(*) FROM usuarios WHERE correo = 'probe@example.test'", Integer.class))
                .isEqualTo(1);
    }
}
