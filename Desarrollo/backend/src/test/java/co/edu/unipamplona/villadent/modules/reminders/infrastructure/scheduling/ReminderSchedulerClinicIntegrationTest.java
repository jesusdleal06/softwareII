package co.edu.unipamplona.villadent.modules.reminders.infrastructure.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.DueReminderReader;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.support.CapturingReminderSender;
import co.edu.unipamplona.villadent.support.ReminderTestConfiguration;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The global poll finds the clinics with a due reminder on the platform pool and
 * then processes each one under its own clinic context, so a broken clinic never
 * blocks the rest.
 */
@Import({TestcontainersConfiguration.class, ReminderTestConfiguration.class})
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
class ReminderSchedulerClinicIntegrationTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Autowired
    private SendDueRemindersUseCase sendDueReminders;

    @Autowired
    private DueReminderReader dueReminders;

    @Autowired
    private ReminderRepository reminders;

    @Autowired
    private CapturingReminderSender sender;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    @BeforeEach
    void clearSender() {
        sender.clear();
        jdbcTemplate.update(
                "UPDATE recordatorios SET estado_envio = 'CANCELADO' WHERE estado_envio = 'PROGRAMADO'");
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("CP-RF14-10: each clinic's due reminder is sent in its own context and one failure does not block the other")
    void processesEveryClinicIndependently() {
        long clinicA = TenantContext.DEFAULT_CLINIC_ID;
        long clinicB = TenantTestSupport.createClinic(
                jdbcTemplate, "recordatorio-" + UUID.randomUUID(), "Clínica Recordatorio", true);
        DueReminder dueA = seedDueReminder(clinicA);
        DueReminder dueB = seedDueReminder(clinicB);
        sender.failForClinic(clinicA, new IllegalStateException("token inválido"));

        ReminderScheduler scheduler = new ReminderScheduler(sendDueReminders, dueReminders, clock);
        scheduler.poll();

        assertThat(sender.clinicIds()).containsExactlyInAnyOrder(clinicA, clinicB);
        Reminder failed = of(clinicA, dueA.reminderId());
        assertThat(failed.status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(failed.attempts()).isEqualTo(1);
        assertThat(failed.lastError()).contains("token inválido");
        assertThat(of(clinicB, dueB.reminderId()).status()).isEqualTo(ReminderStatus.ENVIADO);
    }

    private DueReminder seedDueReminder(long clinicId) {
        long dentistId = TenantTestSupport.createDentist(
                jdbcTemplate, clinicId, "Dra. Recordatorio " + UUID.randomUUID());
        long procedureId = TenantTestSupport.createProcedure(
                jdbcTemplate, clinicId, "Limpieza " + UUID.randomUUID(), 30);
        TenantTestSupport.linkProcedure(jdbcTemplate, clinicId, procedureId, dentistId);
        long patientId = TenantTestSupport.createPatient(
                jdbcTemplate, clinicId, "Paciente Recordatorio", TenantTestSupport.uniquePhone());
        LocalDate day = LocalDate.now(BOGOTA).plusDays(3);
        long appointmentId = TenantTestSupport.createAppointment(
                jdbcTemplate, clinicId, patientId, dentistId, procedureId,
                day, LocalTime.of(10, 0), "REC-" + UUID.randomUUID().toString().substring(0, 8), "PENDIENTE");
        LocalDateTime due = LocalDateTime.ofInstant(clock.instant(), BOGOTA).minusMinutes(5);
        long reminderId = TenantContext.callWith(clinicId, () -> reminders.save(
                Reminder.scheduled(appointmentId, ReminderKind.RECORDATORIO, due)).id());
        return new DueReminder(appointmentId, reminderId);
    }

    private Reminder of(long clinicId, long reminderId) {
        return TenantContext.callWith(clinicId, () -> reminders.findById(reminderId).orElseThrow());
    }

    private record DueReminder(long appointmentId, long reminderId) {
    }
}
