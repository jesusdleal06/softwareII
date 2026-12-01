package co.edu.unipamplona.villadent.modules.reminders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens.AppointmentRepository;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.support.CapturingReminderSender;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.ReminderTestConfiguration;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@Import({TestcontainersConfiguration.class, ReminderTestConfiguration.class})
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
@ExtendWith(ClinicOneTenantExtension.class)
class ReminderFailureIntegrationTest {

    private static final long CLINIC = TenantContext.DEFAULT_CLINIC_ID;

    @Autowired
    private SendDueRemindersUseCase sendDue;

    @Autowired
    private ReminderRepository reminders;

    @Autowired
    private CapturingReminderSender sender;

    @Autowired
    private JdbcTemplate db;

    @MockitoSpyBean
    private AppointmentRepository appointments;

    private long appointment(String name, String code) {
        long patient = TenantTestSupport.createPatient(
                db, CLINIC, name, TenantTestSupport.uniquePhone());
        long dentist = TenantTestSupport.createDentist(db, CLINIC, "Dra. Prueba");
        long procedure = TenantTestSupport.createProcedure(db, CLINIC, "Limpieza " + TenantTestSupport.uniquePhone(), 30);
        return TenantTestSupport.createAppointment(
                db, CLINIC, patient, dentist, procedure,
                LocalDate.of(2026, 10, 21), LocalTime.of(9, 0), code, "PENDIENTE");
    }

    private Reminder dueReminder(long appointmentId) {
        return reminders.save(Reminder.scheduled(
                appointmentId, ReminderKind.RECORDATORIO, LocalDateTime.of(2026, 10, 20, 8, 0)));
    }

    @Test
    @DisplayName("A poisoned reminder is recorded and the batch of its clinic continues")
    void aPoisonedReminderIsRecordedAndTheBatchContinues() {
        long brokenAppointment = appointment("Paciente Roto", "RC-ROTO-" + TenantTestSupport.uniquePhone());
        long healthyAppointment = appointment("Paciente Sano", "RC-SANO-" + TenantTestSupport.uniquePhone());
        Reminder broken = dueReminder(brokenAppointment);
        Reminder healthy = dueReminder(healthyAppointment);

        // The save of the manage-link hash fails inside the delivery transaction,
        // which is exactly what leaves it rollback-only after a partial write.
        doThrow(new IllegalStateException("no se pudo guardar la cita"))
                .when(appointments).save(argThat(value -> brokenAppointment == value.id()));

        assertThatCode(() -> sendDue.sendDue()).doesNotThrowAnyException();

        Reminder brokenAfter = TenantContext.callWith(
                CLINIC, () -> reminders.findById(broken.id()).orElseThrow());
        Reminder healthyAfter = TenantContext.callWith(
                CLINIC, () -> reminders.findById(healthy.id()).orElseThrow());

        assertThat(brokenAfter.attempts()).isEqualTo(1);
        assertThat(brokenAfter.status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(brokenAfter.lastError()).isEqualTo("no se pudo guardar la cita");
        assertThat(healthyAfter.status()).isEqualTo(ReminderStatus.ENVIADO);
        assertThat(sender.messages()).hasSize(1);
    }
}
