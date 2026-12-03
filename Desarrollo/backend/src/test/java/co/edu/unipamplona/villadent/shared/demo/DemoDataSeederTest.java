package co.edu.unipamplona.villadent.shared.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.DentistResult;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ListDentistsUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ListSchedulesUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ScheduleResult;
import co.edu.unipamplona.villadent.modules.procedures.domain.ports.drivers.ListProceduresUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ListUsersUseCase;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

/**
 * The seeder runs only for the clinics listed as demo clinics, so one case adds
 * its own listed clinic that closes the weekend; the context is dropped afterwards
 * so that clinic never reaches another suite that shares this cached context.
 */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.demo.clinic-slugs=demo,clinica-finde,clinica-cerrada,missing-clinic"
})
@ActiveProfiles("demo")
class DemoDataSeederTest {

    /** Monday to Friday with both shifts, plus Sunday morning: the clinic working hours (S1). */
    private static final int SHIFTS_PER_DENTIST = 5 * 2 + 1;

    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private ListUsersUseCase users;

    @Autowired
    private ListDentistsUseCase dentists;

    @Autowired
    private ListSchedulesUseCase schedules;

    @Autowired
    private ListProceduresUseCase procedures;

    /** Owner pool: a fixture clinic is written around row level security. */
    @Autowired
    private JdbcTemplate db;

    @BeforeEach
    void selectClinic() {
        TenantContext.set(clinicId("demo"));
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void seedsThePrototypeDataAndCanRunAgain() throws Exception {
        assertThat(users.list()).extracting(user -> user.email())
                .contains("ana@villadent.co", "laura@villadent.co");
        assertThat(dentists.list()).extracting(DentistResult::name)
                .contains("Laura Villamizar", "Andrés Peña", "Camila Ortiz");
        assertThat(procedures.list()).extracting(procedure -> procedure.name())
                .contains("Limpieza", "Calza (resina)", "Valoración", "Exodoncia",
                        "Instalación de brackets");

        DentistResult laura = dentist("Laura Villamizar");
        assertThat(laura.profile().firstName()).isEqualTo("Laura");
        assertThat(laura.profile().firstSurname()).isEqualTo("Villamizar");
        assertThat(laura.profile().academicTitles()).containsExactly("Profesional en Odontología");
        assertThat(laura.profile().description()).isEqualTo("Atiende con cita previa en la clínica.");
        int schedulesBefore = schedules.listByDentist(laura.id()).size();
        assertThat(schedulesBefore).isEqualTo(SHIFTS_PER_DENTIST);

        seeder.run(new DefaultApplicationArguments(new String[0]));

        assertThat(users.list()).extracting(user -> user.email())
                .containsOnlyOnce("ana@villadent.co", "laura@villadent.co");
        assertThat(schedules.listByDentist(laura.id())).hasSize(schedulesBefore);
        assertThat(dentists.list()).extracting(DentistResult::name)
                .containsOnlyOnce("Laura Villamizar", "Andrés Peña", "Camila Ortiz");
    }

    @Test
    void seedsTheClinicWorkingHoursAndNeverSaturday() {
        for (String name : List.of("Laura Villamizar", "Andrés Peña", "Camila Ortiz")) {
            List<ScheduleResult> shifts = schedules.listByDentist(dentist(name).id());

            assertThat(shifts).as("horarios de %s", name).hasSize(SHIFTS_PER_DENTIST);
            // Sábado cerrado: ni un solo horario, ni activo ni inactivo.
            assertThat(shifts).as("horarios de %s", name)
                    .noneMatch(schedule -> schedule.dayOfWeek() == 6);
            assertThat(shifts).as("domingo de %s", name)
                    .filteredOn(schedule -> schedule.dayOfWeek() == 7)
                    .extracting(ScheduleResult::start, ScheduleResult::end)
                    .containsExactly(tuple(LocalTime.of(8, 0), LocalTime.of(13, 0)));
        }
    }

    @Test
    void aClinicClosedOnTheWeekendDoesNotAbortTheSeedingAndGetsOnlyItsOpenDays() {
        long clinicId = createClinicClosedOnTheWeekend();

        // Before the fix this threw InvalidScheduleException: "La clínica no atiende ese día."
        seeder.run(new DefaultApplicationArguments(new String[0]));

        TenantContext.runWith(clinicId, () -> {
            List<DentistResult> seeded = dentists.list();
            assertThat(seeded).extracting(DentistResult::name)
                    .containsExactlyInAnyOrder("Laura Villamizar", "Andrés Peña", "Camila Ortiz");
            for (DentistResult dentist : seeded) {
                List<ScheduleResult> shifts = schedules.listByDentist(dentist.id());
                assertThat(shifts).as("horarios de %s", dentist.name()).hasSize(10);
                for (int day : List.of(1, 2, 3, 4, 5)) {
                    assertThat(shifts).as("día %d de %s", day, dentist.name())
                            .filteredOn(shift -> shift.dayOfWeek() == day)
                            .extracting(ScheduleResult::start, ScheduleResult::end)
                            .containsExactlyInAnyOrder(
                                    tuple(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                                    tuple(LocalTime.of(14, 0), LocalTime.of(18, 0)));
                }
                // Cerrada el fin de semana: ni sábado ni domingo, los días que no atiende.
                assertThat(shifts).as("fin de semana de %s", dentist.name())
                        .noneMatch(shift -> shift.dayOfWeek() >= 6);
            }
        });
    }

    @Test
    void aClinicClosedEveryDayStartsAndGetsNoDemoShifts() {
        long clinicId = createClinic("clinica-cerrada", "Clínica siempre cerrada");

        seeder.run(new DefaultApplicationArguments(new String[0]));

        TenantContext.runWith(clinicId, () -> {
            List<DentistResult> seeded = dentists.list();
            assertThat(seeded).extracting(DentistResult::name)
                    .containsExactlyInAnyOrder("Laura Villamizar", "Andrés Peña", "Camila Ortiz");
            // Sin horarios de atención no hay turno válido: se siembra el equipo, no la agenda.
            for (DentistResult dentist : seeded) {
                assertThat(schedules.listByDentist(dentist.id()))
                        .as("horarios de %s", dentist.name()).isEmpty();
            }
        });
    }

    @Test
    void theSeededDemoClinicKeepsTheFullDemoWeek() {
        TenantContext.runWith(clinicId("demo"), () -> {
            List<DentistResult> seeded = dentists.list();
            assertThat(seeded).isNotEmpty();
            for (DentistResult dentist : seeded) {
                assertFullDemoWeek(schedules.listByDentist(dentist.id()), dentist.name());
            }
        });
    }

    @Test
    void aClinicNotListedAsDemoGetsNoDemoData() throws Exception {
        long realClinic = createClinic("clinica-real", "Clínica real");

        seeder.run(new DefaultApplicationArguments(new String[0]));

        for (long clinicId : List.of(realClinic, TenantContext.DEFAULT_CLINIC_ID)) {
            TenantContext.runWith(clinicId, () -> {
                assertThat(users.list()).as("usuarios de la clínica %s", clinicId).isEmpty();
                assertThat(dentists.list()).as("odontólogos de la clínica %s", clinicId).isEmpty();
                assertThat(procedures.list()).as("procedimientos de la clínica %s", clinicId)
                        .isEmpty();
            });
        }
    }

    @Test
    void anUnknownListedSlugIsSkippedAndTheDemoClinicIsStillSeeded() throws Exception {
        seeder.run(new DefaultApplicationArguments(new String[0]));

        assertThat(clinicId("missing-clinic")).isEqualTo(-1);
        assertThat(dentists.list()).extracting(DentistResult::name)
                .containsExactlyInAnyOrder("Laura Villamizar", "Andrés Peña", "Camila Ortiz");
    }

    private void assertFullDemoWeek(List<ScheduleResult> shifts, String where) {
        assertThat(shifts).as("horarios de %s", where).hasSize(SHIFTS_PER_DENTIST);
        // Sábado cerrado: ni un solo horario, ni activo ni inactivo.
        assertThat(shifts).as("horarios de %s", where)
                .noneMatch(schedule -> schedule.dayOfWeek() == 6);
        for (int day : List.of(1, 2, 3, 4, 5)) {
            assertThat(shifts).as("día %d de %s", day, where)
                    .filteredOn(schedule -> schedule.dayOfWeek() == day)
                    .extracting(ScheduleResult::start, ScheduleResult::end)
                    .containsExactlyInAnyOrder(
                            tuple(LocalTime.of(8, 0), LocalTime.of(12, 0)),
                            tuple(LocalTime.of(14, 0), LocalTime.of(18, 0)));
        }
        assertThat(shifts).as("domingo de %s", where)
                .filteredOn(schedule -> schedule.dayOfWeek() == 7)
                .extracting(ScheduleResult::start, ScheduleResult::end)
                .containsExactly(tuple(LocalTime.of(8, 0), LocalTime.of(13, 0)));
    }

    /**
     * A clinic created outside the demo seeders, like the one the platform panel
     * provisions: it opens Monday to Friday and closes the weekend.
     */
    private long createClinicClosedOnTheWeekend() {
        long id = createClinic("clinica-finde", "Clínica fin de semana");
        for (int day = 1; day <= 5; day++) {
            addClinicShift(id, day, "Mañana", LocalTime.of(8, 0), LocalTime.of(12, 0));
            addClinicShift(id, day, "Tarde", LocalTime.of(14, 0), LocalTime.of(18, 0));
        }
        return id;
    }

    /** An active clinic with no opening hours at all: every day is closed. */
    private long createClinic(String slug, String name) {
        Long id = db.queryForObject("""
                INSERT INTO clinicas (slug, nombre, nombre_corto, activa)
                VALUES (?, ?, ?, TRUE)
                ON CONFLICT (slug) DO UPDATE SET activa = TRUE
                RETURNING id_clinica
                """, Long.class, slug, name, name);
        db.update("""
                INSERT INTO configuracion_clinica (id_clinica) VALUES (?)
                ON CONFLICT (id_clinica) DO NOTHING
                """, id);
        db.update("DELETE FROM horarios_clinica WHERE id_clinica = ?", id);
        return id;
    }

    private void addClinicShift(long clinicId, int day, String name, LocalTime start, LocalTime end) {
        db.update("""
                INSERT INTO horarios_clinica
                    (id_clinica, dia_semana, nombre_turno, hora_inicio, hora_fin, activo)
                VALUES (?, ?, ?, ?, ?, TRUE)
                """, clinicId, day, name, start, end);
    }

    private long clinicId(String slug) {
        List<Long> ids = db.queryForList(
                "SELECT id_clinica FROM clinicas WHERE slug = ?", Long.class, slug);
        return ids.isEmpty() ? -1 : ids.get(0);
    }

    private DentistResult dentist(String name) {
        return dentists.list().stream()
                .filter(dentist -> dentist.name().equals(name))
                .findFirst()
                .orElseThrow();
    }
}
