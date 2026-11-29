package co.edu.unipamplona.villadent.shared.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicScheduleUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.model.Schedule;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens.ScheduleRepository;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import java.sql.Connection;
import java.time.LocalTime;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;

/**
 * A14 (spec section 4.4): the cleanup migration runs on a database that already applied
 * V7, so it must leave the rows V7 left behind untouched while removing the global
 * appointment counter, and the clinic schedule must keep coming from horarios_clinica.
 * Replaying it is a no-op, because nothing may depend on being run exactly once.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@ExtendWith(ClinicOneTenantExtension.class)
class LegacyClinicHoursCleanupMigrationTest {

    private static final Resource MIGRATION =
            new ClassPathResource("db/migration/V18__cleanup_legacy_clinic_hours.sql");

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    @Qualifier("ownerDataSource")
    private DataSource ownerDataSource;

    @Autowired
    private GetClinicScheduleUseCase getClinicSchedule;

    @Autowired
    private ScheduleRepository scheduleRepository;

    @Test
    @DisplayName("A14 (spec 4.4): V18 drops the global appointment counter and keeps every dentist row")
    void dropsTheGlobalSequenceAndKeepsEveryDentistRow() throws Exception {
        long dentistId = insertDentist("Dra. Prueba Limpieza");
        // A database that already applied V7: Monday with both shifts, the Saturday rows
        // V7 deactivated as history and the Sunday morning V7 added to every dentist.
        insertShift(dentistId, 1, "08:00", "12:00", true);
        insertShift(dentistId, 1, "14:00", "18:00", true);
        insertShift(dentistId, 6, "08:00", "12:00", false);
        insertShift(dentistId, 6, "14:00", "18:00", false);
        insertShift(dentistId, 7, "08:00", "13:00", true);
        List<Shift> before = shifts(dentistId);
        long rowsBefore = countDentistShifts();
        // V2 still created the old counter, and V10 and V13 copied its last value, so a
        // database migrated from V17 still holds it; recreate it when V18 already ran here.
        jdbc.execute("CREATE SEQUENCE IF NOT EXISTS citas_codigo_seq START WITH 1001");
        assertThat(globalSequenceExists()).as("the old database still has the sequence").isTrue();

        runMigration();
        // Re-running it is a no-op: nothing to drop and nothing to insert.
        runMigration();

        assertThat(globalSequenceExists()).as("citas_codigo_seq is gone").isFalse();
        assertThat(countDentistShifts())
                .as("the migration deletes no dentist row")
                .isEqualTo(rowsBefore);
        assertThat(shifts(dentistId)).containsExactlyElementsOf(before);
        // The deactivated Saturday rows are still the dentist's history, readable as such.
        assertThat(scheduleRepository.findByDentistId(dentistId))
                .filteredOn(schedule -> schedule.dayOfWeek() == 6)
                .extracting(Schedule::start, Schedule::isActive)
                .containsExactly(
                        tuple(LocalTime.of(8, 0), false),
                        tuple(LocalTime.of(14, 0), false));
    }

    @Test
    @DisplayName("CP-RF14-01: the clinic schedule comes from horarios_clinica after the cleanup")
    void theClinicScheduleStillComesFromTheClinicTable() throws Exception {
        long dentistId = insertDentist("Dr. Prueba Jornada");
        // A dentist row that contradicts the clinic schedule (open on Saturday). It is the
        // dentist's availability, so the cleanup keeps it and the clinic schedule ignores it.
        insertShift(dentistId, 6, "08:00", "12:00", true);

        runMigration();

        ClinicSchedule schedule = getClinicSchedule.getSchedule(TenantContext.DEFAULT_CLINIC_ID);
        assertThat(schedule.shiftsOf(1))
                .extracting(ClinicShift::name, ClinicShift::start, ClinicShift::end)
                .containsExactly(
                        tuple("Mañana", LocalTime.of(8, 0), LocalTime.of(12, 0)),
                        tuple("Tarde", LocalTime.of(14, 0), LocalTime.of(18, 0)));
        assertThat(schedule.isOpenOn(6)).as("the clinic stays closed on Saturday").isFalse();
        assertThat(schedule.shiftsOf(7))
                .extracting(ClinicShift::name, ClinicShift::start, ClinicShift::end)
                .containsExactly(tuple("Mañana", LocalTime.of(8, 0), LocalTime.of(13, 0)));
        // The dentist row is untouched: nothing is moved or deleted by a cleanup.
        assertThat(shifts(dentistId))
                .containsExactly(new Shift(6, LocalTime.of(8, 0), LocalTime.of(12, 0), true));
    }

    @Test
    @DisplayName("A14 (spec 4.4): V18 documents horarios_odontologo as dentist availability")
    void documentsTheTableAsDentistAvailability() throws Exception {
        jdbc.execute("COMMENT ON TABLE horarios_odontologo IS NULL");
        assertThat(tableComment()).isNull();

        runMigration();

        assertThat(tableComment())
                .as("the table no longer reads as the clinic schedule")
                .contains("horarios_clinica");
    }

    private long insertDentist(String name) {
        return jdbc.queryForObject("""
                insert into odontologos (nombre, especialidad, activo, id_clinica)
                values (?, 'Odontología general', true, 1)
                returning id_odontologo
                """, Long.class, name);
    }

    private void runMigration() throws Exception {
        // The migration is replayed on the migrated schema, so it runs as the owner
        // connection: dropping a sequence and commenting a table belong to its owner.
        try (Connection connection = ownerDataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, MIGRATION);
        }
    }

    private void insertShift(long dentistId, int dayOfWeek, String start, String end, boolean active) {
        jdbc.update("""
                insert into horarios_odontologo
                    (id_odontologo, dia_semana, hora_inicio, hora_fin, activo, id_clinica)
                values (?, ?, ?, ?, ?, 1)
                """, dentistId, dayOfWeek, LocalTime.parse(start), LocalTime.parse(end), active);
    }

    private long countDentistShifts() {
        return jdbc.queryForObject("select count(*) from horarios_odontologo", Long.class);
    }

    private boolean globalSequenceExists() {
        return jdbc.queryForObject(
                "select to_regclass('citas_codigo_seq') is not null", Boolean.class);
    }

    private String tableComment() {
        return jdbc.queryForObject(
                "select obj_description('horarios_odontologo'::regclass, 'pg_class')", String.class);
    }

    private List<Shift> shifts(long dentistId) {
        return jdbc.query("""
                select dia_semana, hora_inicio, hora_fin, activo
                  from horarios_odontologo
                 where id_odontologo = ?
                 order by dia_semana, hora_inicio
                """,
                (rs, rowNumber) -> new Shift(
                        rs.getInt("dia_semana"),
                        rs.getTime("hora_inicio").toLocalTime(),
                        rs.getTime("hora_fin").toLocalTime(),
                        rs.getBoolean("activo")),
                dentistId);
    }

    private record Shift(int dayOfWeek, LocalTime start, LocalTime end, boolean active) {
    }
}
