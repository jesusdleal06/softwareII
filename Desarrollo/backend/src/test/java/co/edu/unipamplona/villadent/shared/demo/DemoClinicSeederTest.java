package co.edu.unipamplona.villadent.shared.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        // The demo clinic is created by the seeder, but it is not the clinic listed as a
        // demo clinic here: the test fixture already gives Villadent the phone number id
        // used by the public booking tests, so a second clinic cannot use it.
        "app.demo.clinic-slugs=clinica-demo-test,missing-clinic",
        "app.credentials-key=demo-test-credentials-key-change-me",
        "app.demo.whatsapp-token=demo-test-fictitious-token"
})
@ActiveProfiles("demo")
class DemoClinicSeederTest {

    private static final String LISTED_SLUG = "clinica-demo-test";

    @Autowired
    private DemoClinicSeeder seeder;

    @Autowired
    private JdbcTemplate platformJdbc;

    private long clinicId(String slug) {
        List<Long> ids = platformJdbc.queryForList(
                "select id_clinica from clinicas where slug = ?", Long.class, slug);
        return ids.isEmpty() ? -1 : ids.get(0);
    }

    private long credentialsOf(long clinicId) {
        return platformJdbc.queryForObject(
                "select count(*) from credenciales_whatsapp where id_clinica = ?",
                Long.class, clinicId);
    }

    private long ensureListedClinic() {
        Long id = platformJdbc.queryForObject("""
                INSERT INTO clinicas (slug, nombre, nombre_corto, activa)
                VALUES (?, 'Clínica demo de prueba', 'Demo test', TRUE)
                ON CONFLICT (slug) DO UPDATE SET activa = TRUE
                RETURNING id_clinica
                """, Long.class, LISTED_SLUG);
        assertThat(id).isNotNull();
        return id;
    }

    private long ensureUnlistedClinic() {
        Long id = platformJdbc.queryForObject("""
                INSERT INTO clinicas (slug, nombre, nombre_corto, activa)
                VALUES ('clinica-real', 'Clínica real', 'Real', TRUE)
                ON CONFLICT (slug) DO UPDATE SET activa = TRUE
                RETURNING id_clinica
                """, Long.class);
        assertThat(id).isNotNull();
        return id;
    }

    private void runSeeder() {
        seeder.run(new DefaultApplicationArguments(new String[0]));
    }

    @AfterEach
    void cleanSeededCredentials() {
        platformJdbc.update("""
                DELETE FROM credenciales_whatsapp
                WHERE id_clinica IN (
                    SELECT id_clinica FROM clinicas WHERE slug IN (?, ?))
                """, LISTED_SLUG, "clinica-real");
    }

    @Test
    @DisplayName("The demo profile creates the demo clinic and seeds credentials only for listed clinics")
    void theDemoProfileSeedsASecondClinic() {
        long demo = clinicId("demo");
        long listed = ensureListedClinic();

        runSeeder();

        assertThat(demo).isPositive();
        assertThat(platformJdbc.queryForObject(
                "select count(*) from configuracion_clinica where id_clinica = ?", Long.class, demo))
                .isEqualTo(1);
        assertThat(platformJdbc.queryForObject(
                "select count(*) from horarios_clinica where id_clinica = ?", Long.class, demo))
                .isPositive();
        assertThat(platformJdbc.queryForObject(
                "select nombre from clinicas where id_clinica = 1", String.class))
                .isEqualTo("Centro Odontológico Villadent");
        // The demo clinic is created, but it is not listed: it gets no credentials.
        assertThat(credentialsOf(demo)).isZero();
        assertThat(credentialsOf(listed)).isEqualTo(1);
        assertThat(platformJdbc.queryForObject(
                "select numero_negocio from credenciales_whatsapp where id_clinica = ?",
                String.class, listed))
                .isEqualTo("573000000000");
    }

    @Test
    @DisplayName("An active clinic that is not listed as a demo clinic stays untouched")
    void aClinicNotListedAsDemoGetsNoWhatsAppCredentials() {
        long listed = ensureListedClinic();
        long real = ensureUnlistedClinic();

        runSeeder();

        assertThat(credentialsOf(real)).isZero();
        assertThat(credentialsOf(listed)).isEqualTo(1);
    }

    @Test
    @DisplayName("A listed slug that does not exist is skipped without failing")
    void anUnknownListedSlugIsSkipped() {
        long listed = ensureListedClinic();

        assertThatCode(this::runSeeder).doesNotThrowAnyException();

        assertThat(clinicId("missing-clinic")).isEqualTo(-1);
        assertThat(credentialsOf(listed)).isEqualTo(1);
    }

    @Test
    @DisplayName("Existing demo WhatsApp credentials are never overwritten")
    void existingCredentialsAreNotOverwritten() {
        long listed = ensureListedClinic();
        runSeeder();
        platformJdbc.update(
                "update credenciales_whatsapp set numero_negocio = ? where id_clinica = ?",
                "999999999999", listed);

        runSeeder();

        assertThat(platformJdbc.queryForObject(
                "select numero_negocio from credenciales_whatsapp where id_clinica = ?",
                String.class, listed))
                .isEqualTo("999999999999");
        assertThat(credentialsOf(listed)).isEqualTo(1);
    }

    @Test
    @DisplayName("Running the demo seeder again does not duplicate the clinic")
    void theSeederIsIdempotent() {
        long demo = clinicId("demo");
        long listed = ensureListedClinic();
        runSeeder();
        long schedule = platformJdbc.queryForObject(
                "select count(*) from horarios_clinica where id_clinica = ?", Long.class, demo);

        runSeeder();

        assertThat(platformJdbc.queryForObject(
                "select count(*) from clinicas where slug = 'demo'", Long.class)).isEqualTo(1);
        assertThat(platformJdbc.queryForObject(
                "select count(*) from horarios_clinica where id_clinica = ?", Long.class, demo))
                .isEqualTo(schedule);
        assertThat(credentialsOf(listed)).isEqualTo(1);
        assertThat(credentialsOf(demo)).isZero();
    }
}
