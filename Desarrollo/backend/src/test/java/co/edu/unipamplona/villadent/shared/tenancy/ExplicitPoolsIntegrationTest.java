package co.edu.unipamplona.villadent.shared.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.time.LocalDate;
import java.time.LocalTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Boots the real production wiring ({@code explicit-pools=true}, i.e.
 * {@link DataSourceConfiguration}) against PostgreSQL, proving that the two
 * pools and the startup check behave as the security model requires. The rest of
 * the suite replaces these pools with {@code explicit-pools=false}, so this is
 * the only coverage of the code that actually runs in production.
 */
@SpringBootTest(properties = {
        "app.datasource.explicit-pools=true",
        "app.bootstrap-admin.enabled=false"
})
class ExplicitPoolsIntegrationTest {

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
                    .withCommand("postgres", "-c", "max_connections=300")
                    .withInitScript("db/test-db-roles.sql");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "agendapro_app");
        registry.add("spring.datasource.password", () -> "test-app-password");
        registry.add("spring.datasource.platform.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.platform.username", () -> "agendapro_platform");
        registry.add("spring.datasource.platform.password", () -> "test-platform-password");
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.user", POSTGRES::getUsername);
        registry.add("spring.flyway.password", POSTGRES::getPassword);
    }

    @Autowired
    @Qualifier("jdbcTemplate")
    private JdbcTemplate applicationJdbc;

    @Autowired
    @Qualifier("platformJdbcTemplate")
    private JdbcTemplate platformJdbc;

    @Autowired
    @Qualifier("dataSource")
    private DataSource applicationDataSource;

    @Autowired
    @Qualifier("platformDataSource")
    private DataSource platformDataSource;

    @Test
    @DisplayName("CP-RF14-17: the application pool is the default template and the startup check passes")
    void theApplicationPoolIsTheDefaultTemplate() {
        assertThat(applicationJdbc).isNotSameAs(platformJdbc);
        assertThat(applicationJdbc.queryForObject("SELECT current_user", String.class))
                .isEqualTo("agendapro_app");
        assertThat(platformJdbc.queryForObject("SELECT current_user", String.class))
                .isEqualTo("agendapro_platform");
    }

    @Test
    @DisplayName("CP-RF14-17: without a clinic the application pool reads no appointments or patients")
    void withoutAClinicTheApplicationPoolReadsNoRows() {
        JdbcTemplate owner = ownerJdbc();
        long clinicId = TenantTestSupport.createClinic(owner, "explicit-rls", "Explicit RLS", true);
        seedAppointment(owner, clinicId, "EXPLICIT-001");

        assertThat(owner.queryForObject("SELECT count(*) FROM citas", Long.class)).isPositive();

        TenantContext.beginRequest();
        try {
            assertThat(applicationJdbc.queryForObject("SELECT count(*) FROM citas", Long.class))
                    .isZero();
            assertThat(applicationJdbc.queryForObject("SELECT count(*) FROM pacientes", Long.class))
                    .isZero();
        } finally {
            TenantContext.clear();
            TenantContext.endRequest();
        }
    }

    @Test
    @DisplayName("CP-RF14-17: the application pool only sees the clinic of the request")
    void theApplicationPoolIsolatesClinics() {
        JdbcTemplate owner = ownerJdbc();
        long clinicA = TenantTestSupport.createClinic(owner, "explicit-a", "Explicit A", true);
        long clinicB = TenantTestSupport.createClinic(owner, "explicit-b", "Explicit B", true);
        seedAppointment(owner, clinicA, "EXPLICIT-A");
        seedAppointment(owner, clinicB, "EXPLICIT-B");

        TenantContext.beginRequest();
        try {
            TenantContext.set(clinicA);
            assertThat(applicationJdbc.queryForList("SELECT id_clinica FROM citas", Long.class))
                    .containsOnly(clinicA);

            TenantContext.set(clinicB);
            assertThat(applicationJdbc.queryForList("SELECT id_clinica FROM citas", Long.class))
                    .containsOnly(clinicB);
        } finally {
            TenantContext.clear();
            TenantContext.endRequest();
        }
    }

    @Test
    @DisplayName("CP-RF14-18: the startup check rejects a privileged application role and a non-bypassing platform role")
    void theStartupCheckFailsForWrongRoles() {
        DataSource owner = ownerDataSource();

        // A superuser application pool would silently disable row level security.
        assertThatThrownBy(() -> new RlsRoleStartupCheck(owner, platformDataSource, true)
                .afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_USER");

        // A platform pool without BYPASSRLS would hide every platform row.
        assertThatThrownBy(() -> new RlsRoleStartupCheck(applicationDataSource, applicationDataSource, true)
                .afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PLATFORM_DB_USER");

        // The real wiring passes, and the check can be disabled explicitly.
        assertThatCode(() -> new RlsRoleStartupCheck(applicationDataSource, platformDataSource, true)
                .afterPropertiesSet())
                .doesNotThrowAnyException();
        assertThatCode(() -> new RlsRoleStartupCheck(owner, applicationDataSource, false)
                .afterPropertiesSet())
                .doesNotThrowAnyException();
    }

    private static void seedAppointment(JdbcTemplate owner, long clinicId, String code) {
        long patientId = TenantTestSupport.createPatient(
                owner, clinicId, "Paciente " + code, TenantTestSupport.uniquePhone());
        long dentistId = TenantTestSupport.createDentist(owner, clinicId, "Odontólogo " + code);
        long procedureId = TenantTestSupport.createProcedure(owner, clinicId, "Limpieza " + code, 30);
        TenantTestSupport.createAppointment(
                owner,
                clinicId,
                patientId,
                dentistId,
                procedureId,
                LocalDate.now().plusDays(1),
                LocalTime.of(9, 0),
                code,
                "CONFIRMADA");
    }

    private static JdbcTemplate ownerJdbc() {
        return new JdbcTemplate(ownerDataSource());
    }

    private static DataSource ownerDataSource() {
        return new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
