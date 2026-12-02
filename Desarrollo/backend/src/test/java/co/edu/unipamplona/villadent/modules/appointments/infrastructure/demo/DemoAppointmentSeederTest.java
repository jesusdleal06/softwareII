package co.edu.unipamplona.villadent.modules.appointments.infrastructure.demo;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.Appointment;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.AppointmentStatus;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens.AppointmentRepository;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
        "app.reminders.scheduler.enabled=false",
        "app.demo.clinic-slugs=demo"
})
@ActiveProfiles("demo")
class DemoAppointmentSeederTest {

    /**
     * The clinic's own zone. The seeder computes "today" there, so every assertion about
     * past and future appointments has to use the same day, never the UTC one.
     */
    private static final ZoneId CLINIC_ZONE = ZoneId.of("America/Bogota");

    /** A weekday a clinic may keep closed; the demo week seeds four appointments on it. */
    private static final int WEDNESDAY = 3;
    /** Day offset 2 of the demo week: the four appointments the seeder places on Wednesday. */
    private static final int WEDNESDAY_SEEDS_PER_WEEK = 4;
    private static final int SEEDED_WEEKS = 3;

    @Autowired
    private DemoAppointmentSeeder seeder;

    @Autowired
    private AppointmentRepository appointments;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    private long demoClinicId;

    @BeforeEach
    void selectClinic() {
        demoClinicId = clinicId("demo");
        TenantContext.set(demoClinicId);
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    private long clinicId(String slug) {
        Long id = jdbc.queryForObject(
                "SELECT id_clinica FROM clinicas WHERE slug = ?", Long.class, slug);
        return id == null ? -1 : id;
    }

    /**
     * The clinic schedule lives in {@code horarios_clinica}; a deactivated shift is the
     * same closed day the settings screen writes, and the seeder must read it there.
     */
    private void setWeekdayOpen(int dayOfWeek, boolean open) {
        jdbc.update("""
                UPDATE horarios_clinica SET activo = ?
                 WHERE id_clinica = ? AND dia_semana = ?
                """, open, demoClinicId, dayOfWeek);
    }

    /** Empties the agenda and seeds it again, like a demo database that has no appointments. */
    private void reseed() throws Exception {
        jdbc.update("DELETE FROM citas WHERE id_clinica = ?", demoClinicId);
        seeder.run(new DefaultApplicationArguments(new String[0]));
    }

    private List<Appointment> seededWindow() {
        LocalDate today = LocalDate.ofInstant(clock.instant(), CLINIC_ZONE);
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return appointments.findForReport(monday.minusWeeks(1), monday.plusWeeks(1).plusDays(6), null);
    }

    @Test
    @DisplayName("The demo profile fills the previous, current and next week with appointments")
    void fillsThreeWeeksOfAppointments() {
        List<Appointment> seeded = seededWindow();
        LocalDate today = LocalDate.ofInstant(clock.instant(), CLINIC_ZONE);

        assertThat(seeded).hasSize(51);
        // Past days are history: attended, no-show or cancelled, never still pending.
        assertThat(seeded).filteredOn(appointment -> appointment.date().isBefore(today))
                .isNotEmpty()
                .allMatch(appointment -> !appointment.occupiesSlot());
        assertThat(seeded).filteredOn(appointment -> appointment.date().isBefore(today))
                .extracting(Appointment::status)
                .contains(AppointmentStatus.ATENDIDA, AppointmentStatus.NO_ASISTIO, AppointmentStatus.CANCELADA);
        // From today on, the agenda has appointments waiting to happen.
        assertThat(seeded).filteredOn(appointment -> !appointment.date().isBefore(today))
                .extracting(Appointment::status)
                .contains(AppointmentStatus.PENDIENTE, AppointmentStatus.CONFIRMADA);
        // Attendance is only known afterwards: no future appointment is attended or a no-show.
        assertThat(seeded).filteredOn(appointment -> appointment.date().isAfter(today))
                .extracting(Appointment::status)
                .doesNotContain(AppointmentStatus.ATENDIDA, AppointmentStatus.NO_ASISTIO);
    }

    @Test
    @DisplayName("The demo week is Monday to Sunday: no Saturday appointment, Sunday inside 08:00-13:00")
    void respectsTheClinicWorkingHours() {
        List<Appointment> seeded = seededWindow();

        // Sábado cerrado: una cita sembrada ahí abriría la agenda en un día sin atención.
        assertThat(seeded).noneMatch(appointment ->
                appointment.date().getDayOfWeek() == DayOfWeek.SATURDAY);
        assertThat(seeded).filteredOn(appointment ->
                        appointment.date().getDayOfWeek() == DayOfWeek.SUNDAY)
                .isNotEmpty()
                .allSatisfy(appointment -> {
                    assertThat(appointment.time()).isAfterOrEqualTo(LocalTime.of(8, 0));
                    assertThat(appointment.time().plusMinutes(appointment.durationMinutes()))
                            .isBeforeOrEqualTo(LocalTime.of(13, 0));
                });
    }

    @Test
    @DisplayName("A clinic closed on a weekday gets no appointment that day, and loses only those seeds")
    void skipsTheWeekdayTheClinicDoesNotAttend() throws Exception {
        try {
            setWeekdayOpen(WEDNESDAY, false);
            reseed();

            List<Appointment> seeded = seededWindow();

            // Sin consultar el horario, el sembrador reservaba por desplazamiento desde el
            // lunes y la clínica cerrada el miércoles recibía citas ese miércoles igual.
            assertThat(seeded).noneMatch(appointment ->
                    appointment.date().getDayOfWeek() == DayOfWeek.WEDNESDAY);
            assertThat(seeded).hasSize(51 - SEEDED_WEEKS * WEDNESDAY_SEEDS_PER_WEEK);
        } finally {
            setWeekdayOpen(WEDNESDAY, true);
            reseed();
        }
    }

    @Test
    @DisplayName("Seeded patients keep one active appointment each, and no reminder is scheduled")
    void keepsTheBookingRulesAndSchedulesNoReminders() {
        Map<Long, Long> activeByPatient = seededWindow().stream()
                .filter(Appointment::occupiesSlot)
                .collect(Collectors.groupingBy(Appointment::patientId, Collectors.counting()));

        assertThat(activeByPatient.values()).allMatch(count -> count == 1);
        // Demo phones are fictitious: nothing may ever be sent to them.
        assertThat(jdbc.queryForObject("select count(*) from recordatorios", Long.class)).isZero();
    }

    @Test
    @DisplayName("Running the seeder again adds nothing")
    void runningAgainAddsNothing() throws Exception {
        int before = seededWindow().size();

        seeder.run(new DefaultApplicationArguments(new String[0]));

        assertThat(seededWindow()).hasSize(before);
    }

    @Test
    @DisplayName("A clinic that is not listed as a demo clinic gets no appointments")
    void aClinicNotListedAsDemoGetsNoAppointments() throws Exception {
        Long id = jdbc.queryForObject("""
                INSERT INTO clinicas (slug, nombre, nombre_corto, activa)
                VALUES ('clinica-real-citas', 'Clínica real citas', 'Real citas', TRUE)
                ON CONFLICT (slug) DO UPDATE SET activa = TRUE
                RETURNING id_clinica
                """, Long.class);
        assertThat(id).isNotNull();

        seeder.run(new DefaultApplicationArguments(new String[0]));

        TenantContext.runWith(id, () -> assertThat(appointments.count()).isZero());
        TenantContext.runWith(TenantContext.DEFAULT_CLINIC_ID,
                () -> assertThat(appointments.count()).isZero());
    }
}
