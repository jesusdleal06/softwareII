package co.edu.unipamplona.villadent.modules.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.ScheduleReminderUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.DueReminderReader;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ManageTokenGenerator;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.modules.reminders.infrastructure.scheduling.ReminderScheduler;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.support.CapturingReminderSender;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.MutableClock;
import co.edu.unipamplona.villadent.support.ReminderTestConfiguration;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * CP-RF14-17: a clinic with {@code activa = false} is blocked for its staff,
 * its public routes and its reminders, without affecting other clinics or the
 * platform administration.
 */
@Import({TestcontainersConfiguration.class, ReminderTestConfiguration.class})
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class DeactivatedClinicIntegrationTest {

    private static final String PASSWORD = "clave-segura";
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate db;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private UserRepository users;

    @Autowired
    private ReminderRepository reminders;

    @Autowired
    private CapturingReminderSender sender;

    @Autowired
    private SendDueRemindersUseCase sendDueReminders;

    @Autowired
    private DueReminderReader dueReminders;

    @Autowired
    private ScheduleReminderUseCase scheduleReminder;

    @Autowired
    private ManageTokenGenerator manageTokenGenerator;

    @Autowired
    private MutableClock clock;

    private long clinicId;
    private String slug;
    private String staffEmail;
    private String staffToken;
    private String platformToken;

    @BeforeEach
    void setUp() throws Exception {
        clock.set(LocalDateTime.now(BOGOTA));
        slug = "inactiva-" + UUID.randomUUID().toString().substring(0, 8);
        clinicId = TenantTestSupport.createClinic(db, slug, "Clínica inactiva", true);
        staffEmail = TenantTestSupport.uniqueEmail("auxiliar-inactiva");
        TenantContext.runWith(clinicId, () -> TenantTestSupport.createUser(
                db, clinicId, "Auxiliar de clínica inactiva", staffEmail, passwordHasher.hash(PASSWORD), "AUXILIAR"));
        staffToken = TenantTestSupport.login(mockMvc, slug, staffEmail, PASSWORD);
        platformToken = platformLogin();
        sender.clear();
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("CP-RF14-17: a deactivated clinic rejects its staff's already-issued JWT with 401 and recovers when reactivated")
    void rejectsStaffJwtWhenClinicIsDeactivated() throws Exception {
        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(staffToken)))
                .andExpect(status().isOk());

        setActive(false);

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(staffToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("clinic_inactive"))
                .andExpect(jsonPath("$.detail").value("La clínica está inactiva."));

        setActive(true);

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(staffToken)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("CP-RF14-17: a deactivated clinic rejects staff login without revealing whether the account exists")
    void rejectsStaffLoginWhenClinicIsDeactivated() throws Exception {
        setActive(false);

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Clinic-Slug", slug)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(staffEmail)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("clinic_not_found"))
                .andExpect(jsonPath("$.token").doesNotExist());

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Clinic-Slug", slug)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(TenantTestSupport.uniqueEmail("desconocido"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("clinic_not_found"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("CP-RF14-17: the scheduler neither sends nor burns attempts for a deactivated clinic's pending reminders")
    void schedulerSkipsDeactivatedClinicReminders() throws Exception {
        clock.set(LocalDateTime.of(2026, 10, 20, 10, 0));
        long otherClinicId = TenantTestSupport.createClinic(
                db, "activa-" + UUID.randomUUID().toString().substring(0, 8), "Clínica activa", true);
        DueReminder inactiveDue = seedDueReminder(clinicId);
        DueReminder activeDue = seedDueReminder(otherClinicId);

        deactivateDirect();

        ReminderScheduler scheduler = new ReminderScheduler(sendDueReminders, dueReminders, clock);
        scheduler.poll();

        assertThat(sender.clinicIds()).containsExactly(otherClinicId);

        Reminder inactive = of(clinicId, inactiveDue.reminderId());
        assertThat(inactive.status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(inactive.attempts()).isZero();
        assertThat(inactive.sentAt()).isNull();
        assertThat(inactive.lastError()).isNull();
        assertThat(of(otherClinicId, activeDue.reminderId()).status()).isEqualTo(ReminderStatus.ENVIADO);
    }

    @Test
    @DisplayName("CP-RF14-17: scheduling a due reminder for a deactivated clinic does not send it through the after-commit path")
    void afterCommitDoesNotSendForDeactivatedClinic() throws Exception {
        clock.set(LocalDateTime.of(2026, 10, 20, 10, 0));
        long appointmentId = createFutureAppointment(clinicId);

        deactivateDirect();

        TenantContext.runWith(clinicId, () -> scheduleReminder.schedule(appointmentId));

        assertThat(sender.messages()).isEmpty();
        Reminder reminder = TenantContext.callWith(clinicId,
                () -> reminders.findLatestByAppointmentId(appointmentId).orElseThrow());
        assertThat(reminder.status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(reminder.attempts()).isZero();
        assertThat(reminder.sentAt()).isNull();
    }

    @Test
    @DisplayName("CP-RF14-17: the manage link of a deactivated clinic is refused like its other public routes")
    void manageLinkIsRefusedWhenClinicIsDeactivated() throws Exception {
        clock.set(LocalDateTime.of(2026, 10, 20, 10, 0));
        long appointmentId = createFutureAppointment(clinicId);
        String rawToken = UUID.randomUUID().toString().replace("-", "");
        TenantContext.runWith(clinicId, () -> db.update(
                "UPDATE citas SET token_gestion_hash = ? WHERE id_cita = ?",
                manageTokenGenerator.hash(rawToken), appointmentId));

        mockMvc.perform(get("/api/v1/public/appointments/manage/{token}", rawToken))
                .andExpect(status().isOk());

        deactivateDirect();

        mockMvc.perform(get("/api/v1/public/appointments/manage/{token}", rawToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("clinic_not_found"))
                .andExpect(jsonPath("$.detail").value("No se encontró la clínica."));

        mockMvc.perform(post("/api/v1/public/appointments/manage/{token}/cancel", rawToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("clinic_not_found"));
    }

    @Test
    @DisplayName("CP-RF14-17: deactivating one clinic does not affect other clinics or platform routes")
    void otherClinicsAndPlatformRemainUnaffected() throws Exception {
        String otherSlug = "otra-" + UUID.randomUUID().toString().substring(0, 8);
        long otherClinicId = TenantTestSupport.createClinic(db, otherSlug, "Otra clínica", true);
        String otherEmail = TenantTestSupport.uniqueEmail("auxiliar-otra");
        TenantContext.runWith(otherClinicId, () -> TenantTestSupport.createUser(
                db, otherClinicId, "Auxiliar de otra clínica", otherEmail, passwordHasher.hash(PASSWORD), "AUXILIAR"));
        String otherToken = TenantTestSupport.login(mockMvc, otherSlug, otherEmail, PASSWORD);

        setActive(false);

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(otherToken)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isOk());

        assertThat(platformLogin()).isNotBlank();

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(staffToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("clinic_inactive"));

        setActive(true);

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(staffToken)))
                .andExpect(status().isOk());
    }

    private void setActive(boolean active) throws Exception {
        mockMvc.perform(patch("/api/v1/platform/clinics/{id}", clinicId)
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":" + active + "}"))
                .andExpect(status().isOk());
    }

    private void deactivateDirect() {
        db.update("UPDATE clinicas SET activa = false WHERE id_clinica = ?", clinicId);
    }

    private String platformLogin() throws Exception {
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create("Administrador de plataforma", email,
                passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
        return TenantTestSupport.login(mockMvc, null, email, PASSWORD);
    }

    private String loginBody(String email) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";
    }

    private long createFutureAppointment(long targetClinicId) {
        long dentistId = TenantTestSupport.createDentist(
                db, targetClinicId, "Dr. " + UUID.randomUUID());
        long procedureId = TenantTestSupport.createProcedure(
                db, targetClinicId, "Limpieza " + UUID.randomUUID(), 30);
        TenantTestSupport.linkProcedure(db, targetClinicId, procedureId, dentistId);
        long patientId = TenantTestSupport.createPatient(
                db, targetClinicId, "Paciente " + UUID.randomUUID(), TenantTestSupport.uniquePhone());
        return TenantTestSupport.createAppointment(
                db, targetClinicId, patientId, dentistId, procedureId,
                LocalDate.of(2026, 10, 20), LocalTime.of(15, 0),
                "MAN-" + UUID.randomUUID().toString().substring(0, 8), "PENDIENTE");
    }

    private DueReminder seedDueReminder(long targetClinicId) {
        long dentistId = TenantTestSupport.createDentist(
                db, targetClinicId, "Dra. " + UUID.randomUUID());
        long procedureId = TenantTestSupport.createProcedure(
                db, targetClinicId, "Limpieza " + UUID.randomUUID(), 30);
        TenantTestSupport.linkProcedure(db, targetClinicId, procedureId, dentistId);
        long patientId = TenantTestSupport.createPatient(
                db, targetClinicId, "Paciente " + UUID.randomUUID(), TenantTestSupport.uniquePhone());
        LocalDate day = LocalDate.now(BOGOTA).plusDays(3);
        long appointmentId = TenantTestSupport.createAppointment(
                db, targetClinicId, patientId, dentistId, procedureId,
                day, LocalTime.of(10, 0), "REC-" + UUID.randomUUID().toString().substring(0, 8), "PENDIENTE");
        LocalDateTime due = LocalDateTime.ofInstant(clock.instant(), BOGOTA).minusMinutes(5);
        long reminderId = TenantContext.callWith(targetClinicId, () -> reminders.save(
                Reminder.scheduled(appointmentId, ReminderKind.RECORDATORIO, due)).id());
        return new DueReminder(appointmentId, reminderId);
    }

    private Reminder of(long targetClinicId, long reminderId) {
        return TenantContext.callWith(targetClinicId, () -> reminders.findById(reminderId).orElseThrow());
    }

    private record DueReminder(long appointmentId, long reminderId) {
    }
}
