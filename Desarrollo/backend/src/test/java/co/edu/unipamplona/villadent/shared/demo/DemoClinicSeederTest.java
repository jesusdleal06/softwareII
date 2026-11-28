package co.edu.unipamplona.villadent.shared.demo;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@ActiveProfiles("demo")
class DemoClinicSeederTest {

    @Autowired
    private DemoClinicSeeder seeder;

    @Autowired
    private JdbcTemplate db;

    @Autowired
    private JdbcTemplate platformJdbc;

    private long clinicId() {
        Long id = platformJdbc.queryForObject(
                "select id_clinica from clinicas where slug = 'demo'", Long.class);
        return id == null ? -1 : id;
    }

    @Test
    @DisplayName("The demo profile seeds a second clinic next to Villadent")
    void theDemoProfileSeedsASecondClinic() {
        long demo = clinicId();

        assertThat(demo).isPositive();
        assertThat(platformJdbc.queryForObject(
                "select count(*) from configuracion_clinica where id_clinica = ?", Long.class, demo))
                .isEqualTo(1);
        assertThat(platformJdbc.queryForObject(
                "select count(*) from horarios_clinica where id_clinica = ?", Long.class, demo))
                .isPositive();
        assertThat(platformJdbc.queryForObject(
                "select count(*) from pacientes where id_clinica = ?", Long.class, demo))
                .isPositive();
        assertThat(platformJdbc.queryForObject(
                "select nombre from clinicas where id_clinica = 1", String.class))
                .isEqualTo("Centro Odontológico Villadent");
        // No demo WhatsApp token configured: no credentials row is fabricated.
        assertThat(platformJdbc.queryForObject(
                "select count(*) from credenciales_whatsapp where id_clinica = ?", Long.class, demo))
                .isZero();
    }

    @Test
    @DisplayName("Running the demo seeder again does not duplicate the clinic")
    void theSeederIsIdempotent() {
        long demo = clinicId();
        long patients = platformJdbc.queryForObject(
                "select count(*) from pacientes where id_clinica = ?", Long.class, demo);
        long schedule = platformJdbc.queryForObject(
                "select count(*) from horarios_clinica where id_clinica = ?", Long.class, demo);

        seeder.run(new DefaultApplicationArguments(new String[0]));
        seeder.run(new DefaultApplicationArguments(new String[0]));

        assertThat(platformJdbc.queryForObject(
                "select count(*) from clinicas where slug = 'demo'", Long.class)).isEqualTo(1);
        assertThat(platformJdbc.queryForObject(
                "select count(*) from pacientes where id_clinica = ?", Long.class, demo))
                .isEqualTo(patients);
        assertThat(platformJdbc.queryForObject(
                "select count(*) from horarios_clinica where id_clinica = ?", Long.class, demo))
                .isEqualTo(schedule);
    }
}
