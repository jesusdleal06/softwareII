package co.edu.unipamplona.villadent.modules.appointments.infrastructure.web;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.Appointment;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.AppointmentOrigin;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.AppointmentStatus;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivens.AppointmentRepository;
import co.edu.unipamplona.villadent.modules.dentists.domain.model.Dentist;
import co.edu.unipamplona.villadent.modules.dentists.domain.model.Schedule;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens.DentistRepository;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivens.ScheduleRepository;
import co.edu.unipamplona.villadent.modules.patients.domain.model.Patient;
import co.edu.unipamplona.villadent.modules.patients.domain.ports.drivens.PatientRepository;
import co.edu.unipamplona.villadent.modules.procedures.domain.model.Procedure;
import co.edu.unipamplona.villadent.modules.procedures.domain.ports.drivens.ProcedureRepository;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.ClinicScheduleFixture;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The staff availability read the agenda uses for the manual booking and for rescheduling.
 *
 * <p>The quota is two reads per client IP on purpose: the bug this class guards against is
 * that the manual panel read its hours from the public endpoint, whose hourly brake counted
 * staff traffic from the clinic's address and left the panel without hours.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.rate-limit.enabled=true",
        "app.rate-limit.availability-per-hour=2",
        "app.verification.client-ip-header=" + StaffAvailabilityIntegrationTest.CLIENT_IP_HEADER
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class StaffAvailabilityIntegrationTest {

    static final String CLIENT_IP_HEADER = "X-Forwarded-For";

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DentistRepository dentists;

    @Autowired
    private ScheduleRepository schedules;

    @Autowired
    private ProcedureRepository procedures;

    @Autowired
    private PatientRepository patients;

    @Autowired
    private AppointmentRepository appointments;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    private LocalDate nextWorkingDay() {
        LocalDate date = LocalDate.now(Clock.system(BOGOTA)).plusDays(1);
        while (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            date = date.plusDays(1);
        }
        return date;
    }

    private Dentist dentist(String name, Long userId) {
        return dentists.save(Dentist.create(name, "Odontología general", userId));
    }

    private void schedule(Dentist dentist, LocalDate date) {
        int dayOfWeek = date.getDayOfWeek().getValue();
        schedules.save(Schedule.create(dentist.id(), dayOfWeek, LocalTime.of(8, 0), LocalTime.of(12, 0),
                ClinicScheduleFixture.villadent()));
        schedules.save(Schedule.create(dentist.id(), dayOfWeek, LocalTime.of(14, 0), LocalTime.of(18, 0),
                ClinicScheduleFixture.villadent()));
    }

    private Procedure procedure() {
        return procedures.save(Procedure.create("Limpieza " + UUID.randomUUID(), 30));
    }

    private Patient patient() {
        String phone = "3" + ThreadLocalRandom.current().nextInt(100_000_000, 1_000_000_000);
        return patients.save(Patient.create("Paciente Ficticio", phone));
    }

    private Appointment appointment(
            Patient patient, Dentist dentist, Procedure procedure, LocalDate date, LocalTime time) {
        return appointments.save(new Appointment(
                null,
                "VD-" + ThreadLocalRandom.current().nextInt(1_000_000_000),
                patient.id(),
                dentist.id(),
                procedure.id(),
                date,
                time,
                30,
                AppointmentStatus.CONFIRMADA,
                AppointmentOrigin.WEB,
                UUID.randomUUID().toString().replace("-", "")));
    }

    private User staff(Role role) {
        return users.save(User.create("Usuario de prueba",
                role.name().toLowerCase() + "-" + UUID.randomUUID() + "@villadent.co",
                passwordHasher.hash("clave-segura"), role));
    }

    private String login(User user) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"clave-segura"}
                                """.formatted(user.email())))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private String staffAvailability(Dentist dentist, Procedure procedure, LocalDate date) {
        return "/api/v1/appointments/availability?dentistId=%d&date=%s&procedureId=%d"
                .formatted(dentist.id(), date, procedure.id());
    }

    private String publicAvailability(Dentist dentist, Procedure procedure, LocalDate date) {
        return "/api/v1/public/availability?dentistId=%d&date=%s&procedureId=%d"
                .formatted(dentist.id(), date, procedure.id());
    }

    @Test
    @DisplayName("CP-RF01-01: the staff read hides the occupied slot")
    void hidesTheOccupiedSlot() throws Exception {
        LocalDate date = nextWorkingDay();
        Dentist dentist = dentist("Dra. Laura Villamizar", null);
        schedule(dentist, date);
        Procedure procedure = procedure();
        appointment(patient(), dentist, procedure, date, LocalTime.of(10, 0));
        String token = login(staff(Role.AUXILIAR));

        mockMvc.perform(get(staffAvailability(dentist, procedure, date))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dentistId").value(dentist.id()))
                .andExpect(jsonPath("$.procedureId").value(procedure.id()))
                .andExpect(jsonPath("$.slots", hasItem("08:00")))
                .andExpect(jsonPath("$.slots", hasItem("10:30")))
                .andExpect(jsonPath("$.slots", not(hasItem("10:00"))));
    }

    @Test
    @DisplayName("CP-RF09-04: the staff read answers 401 without a session")
    void rejectsARequestWithoutSession() throws Exception {
        LocalDate date = nextWorkingDay();
        Dentist dentist = dentist("Dr. Andrés Peña", null);
        schedule(dentist, date);
        Procedure procedure = procedure();

        mockMvc.perform(get(staffAvailability(dentist, procedure, date)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CP-RF09-03: a dentist cannot read another dentist's availability")
    void rejectsAnotherDentistsAvailability() throws Exception {
        LocalDate date = nextWorkingDay();
        Dentist other = dentist("Dra. Camila Ortiz", null);
        schedule(other, date);
        Procedure procedure = procedure();
        User dentistUser = staff(Role.ODONTOLOGO);
        Dentist own = dentist("Dr. Diego Becerra", dentistUser.id());
        schedule(own, date);

        mockMvc.perform(get(staffAvailability(other, procedure, date))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + login(dentistUser)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(staffAvailability(own, procedure, date))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + login(dentistUser)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("the staff read does not spend the public hourly quota of the clinic's address")
    void doesNotSpendThePublicQuota() throws Exception {
        LocalDate date = nextWorkingDay();
        Dentist dentist = dentist("Dra. Laura Villamizar", null);
        schedule(dentist, date);
        Procedure procedure = procedure();
        String clinicAddress = "203.0.113.20";
        String token = login(staff(Role.AUXILIAR));

        // The clinic's whole address spends the public quota: two reads and the third is refused.
        mockMvc.perform(get(publicAvailability(dentist, procedure, date))
                        .header(CLIENT_IP_HEADER, clinicAddress))
                .andExpect(status().isOk());
        mockMvc.perform(get(publicAvailability(dentist, procedure, date))
                        .header(CLIENT_IP_HEADER, clinicAddress))
                .andExpect(status().isOk());
        mockMvc.perform(get(publicAvailability(dentist, procedure, date))
                        .header(CLIENT_IP_HEADER, clinicAddress))
                .andExpect(status().isTooManyRequests());

        // The auxiliar still gets the hours of the manual panel from the same address.
        mockMvc.perform(get(staffAvailability(dentist, procedure, date))
                        .header(CLIENT_IP_HEADER, clinicAddress)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots", hasItem("08:00")));
    }
}
