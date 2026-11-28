package co.edu.unipamplona.villadent.shared.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Proves the database, not only the application code, isolates clinics. A
 * future table that gets an {@code id_clinica} column but forgets its policy
 * fails CP-RF14-15 without anyone editing this test.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
class RowLevelSecurityIntegrationTest {

    private record TableSecurity(String table, boolean enabled, boolean forced) {
    }

    @Autowired
    private JdbcTemplate db;

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("CP-RF14-15: every table with a clinic column has row level security enabled and forced")
    void everyClinicTableEnforcesRowLevelSecurity() {
        List<TableSecurity> tables = db.query(
                """
                SELECT c.relname, c.relrowsecurity, c.relforcerowsecurity
                FROM pg_class c
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = 'public'
                  AND c.relkind = 'r'
                  AND EXISTS (SELECT 1
                              FROM information_schema.columns col
                              WHERE col.table_schema = 'public'
                                AND col.table_name = c.relname
                                AND col.column_name = 'id_clinica')
                  -- The clinic registry itself is global: its id_clinica is a key,
                  -- not the tenant of a row, so those tables are not tenant scoped.
                  AND c.relname NOT IN ('clinicas', 'configuracion_clinica',
                                        'credenciales_whatsapp', 'dominios_clinica',
                                        'horarios_clinica')
                ORDER BY c.relname
                """,
                (row, rowNumber) -> new TableSecurity(
                        row.getString("relname"),
                        row.getBoolean("relrowsecurity"),
                        row.getBoolean("relforcerowsecurity")));

        assertThat(tables).as("tables with an id_clinica column").isNotEmpty();
        List<String> unprotected = new ArrayList<>();
        for (TableSecurity table : tables) {
            if (!table.enabled() || !table.forced()) {
                unprotected.add(table.table() + " (enabled=" + table.enabled() + ", forced=" + table.forced() + ")");
            }
        }
        assertThat(unprotected)
                .as("tables that must enable and force row level security")
                .isEmpty();
    }

    @Test
    @DisplayName("CP-RF14-16: without a clinic in the session an application connection reads no appointments or patients")
    void aConnectionWithoutClinicReadsNoRows() throws SQLException {
        long clinicId = TenantTestSupport.createClinic(db, "clinica-rls", "Clínica RLS", true);
        long patientId = TenantTestSupport.createPatient(db, clinicId, "Paciente RLS", TenantTestSupport.uniquePhone());
        long dentistId = TenantTestSupport.createDentist(db, clinicId, "Odontólogo RLS");
        long procedureId = TenantTestSupport.createProcedure(db, clinicId, "Limpieza RLS", 30);
        TenantTestSupport.createAppointment(
                db, clinicId, patientId, dentistId, procedureId,
                LocalDate.now().plusDays(1), LocalTime.of(9, 0), "RLS-001", "CONFIRMADA");

        // Fixtures must be visible to the privileged fixture connection, so the
        // zero-count assertion below proves row level security and not an empty table.
        assertThat(count(db, "citas")).isPositive();
        assertThat(count(db, "pacientes")).isPositive();

        // An HTTP request that resolved no clinic is the real fail-closed case: the
        // application pool tags its connections with an empty clinic, which the
        // policies read as "no rows" instead of falling back to a real clinic.
        TenantContext.beginRequest();
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(true);
            // A never-used connection returns NULL; PostgreSQL leaves an empty
            // string once the setting was used on that pooled connection. Both
            // mean "no clinic", and neither may leak rows.
            assertThat(currentClinicSetting(connection))
                    .as("a request without a clinic must not see any row")
                    .satisfiesAnyOf(
                            value -> assertThat(value).isNull(),
                            value -> assertThat(value).isEmpty());
            assertThat(countRows(connection, "citas")).isZero();
            assertThat(countRows(connection, "pacientes")).isZero();
        } finally {
            TenantContext.endRequest();
        }
    }

    private long count(JdbcTemplate jdbc, String table) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
        return count == null ? 0L : count;
    }

    private String currentClinicSetting(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT current_setting('app.clinic_id', true)")) {
            rows.next();
            return rows.getString(1);
        }
    }

    private long countRows(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT count(*) FROM " + table)) {
            rows.next();
            return rows.getLong(1);
        }
    }
}
