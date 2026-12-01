package co.edu.unipamplona.villadent.modules.reminders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ManageLinkBaseProvider;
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
class ManageLinkRollbackIntegrationTest {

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
    private ManageLinkBaseProvider manageLinkBase;

    private String tokenHash(long appointmentId) {
        return db.queryForObject(
                "select token_gestion_hash from citas where id_cita = ?", String.class, appointmentId);
    }

    @Test
    @DisplayName("A failure after the token was attached does not replace the sent link")
    void aFailureAfterAttachDoesNotCommitTheNewTokenHash() {
        long patient = TenantTestSupport.createPatient(
                db, CLINIC, "Paciente Enlace", TenantTestSupport.uniquePhone());
        long dentist = TenantTestSupport.createDentist(db, CLINIC, "Dr. Enlace");
        long procedure = TenantTestSupport.createProcedure(db, CLINIC, "Limpieza " + TenantTestSupport.uniquePhone(), 30);
        long appointmentId = TenantTestSupport.createAppointment(
                db, CLINIC, patient, dentist, procedure,
                LocalDate.of(2026, 10, 21), LocalTime.of(10, 0), "RC-LINK-" + TenantTestSupport.uniquePhone(), "PENDIENTE");
        String before = tokenHash(appointmentId);
        Reminder reminder = reminders.save(Reminder.scheduled(
                appointmentId, ReminderKind.RECORDATORIO, LocalDateTime.of(2026, 10, 20, 8, 0)));

        // The new hash is written before the base fails; committing it would break
        // the manage link the patient already received.
        doThrow(new IllegalStateException("base del enlace caída")).when(manageLinkBase).base();

        assertThatCode(() -> sendDue.sendDue()).doesNotThrowAnyException();

        assertThat(tokenHash(appointmentId)).isEqualTo(before);
        assertThat(sender.messages()).isEmpty();
        Reminder after = TenantContext.callWith(
                CLINIC, () -> reminders.findById(reminder.id()).orElseThrow());
        assertThat(after.attempts()).isEqualTo(1);
        assertThat(after.status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(after.lastError()).isEqualTo("base del enlace caída");
    }
}
