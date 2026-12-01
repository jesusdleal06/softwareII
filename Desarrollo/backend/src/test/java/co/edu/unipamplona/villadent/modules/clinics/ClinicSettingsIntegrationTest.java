package co.edu.unipamplona.villadent.modules.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.time.LocalDate;
import java.time.LocalTime;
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

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class ClinicSettingsIntegrationTest {

    private static final String PASSWORD = "clave-segura";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private JdbcTemplate db;

    private static void inClinic(long clinicId, Runnable action) {
        TenantContext.runWith(clinicId, action);
    }

    private long clinic(String slug, String name) {
        return TenantTestSupport.createClinic(db, slug, name, true);
    }

    private String user(long clinicId, String role, String prefix) {
        String email = TenantTestSupport.uniqueEmail(prefix);
        inClinic(clinicId, () -> TenantTestSupport.createUser(
                db, clinicId, "Usuario " + prefix, email, passwordHasher.hash(PASSWORD), role));
        return email;
    }

    private String token(long clinicId, String slug, String role) throws Exception {
        return TenantTestSupport.login(mockMvc, slug, user(clinicId, role, slug), PASSWORD);
    }

    private static String body(String name, String timeZone, String color, String shifts) {
        return """
                {
                  "name": "%s",
                  "shortName": "Nombre corto",
                  "address": "Cra. 1 #2-3",
                  "phone": "+57 300 1112233",
                  "timeZone": "%s",
                  "countryCode": "57",
                  "schedule": [
                    {"dayOfWeek": 1, "shifts": %s}
                  ],
                  "branding": {"primaryColor": "%s", "siteDescription": "Sitio"},
                  "privacyPolicy": "Política",
                  "reminderTimes": {"dayBefore": "19:00", "sameDay": "09:00"}
                }
                """.formatted(name, timeZone, shifts, color);
    }

    private static String bodyWithAccent(
            String name, String timeZone, String color, String accent, String shifts) {
        return """
                {
                  "name": "%s",
                  "shortName": "Nombre corto",
                  "address": "Cra. 1 #2-3",
                  "phone": "+57 300 1112233",
                  "timeZone": "%s",
                  "countryCode": "57",
                  "schedule": [
                    {"dayOfWeek": 1, "shifts": %s}
                  ],
                  "branding": {"primaryColor": "%s", "accentColor": "%s", "siteDescription": "Sitio"},
                  "privacyPolicy": "Política",
                  "reminderTimes": {"dayBefore": "19:00", "sameDay": "09:00"}
                }
                """.formatted(name, timeZone, shifts, color, accent);
    }

    private static final String ONE_SHIFT =
            "[{\"name\":\"Mañana\",\"start\":\"09:00\",\"end\":\"11:00\"}]";
    private static final String OVERLAPPING_SHIFTS =
            "[{\"name\":\"Mañana\",\"start\":\"09:00\",\"end\":\"11:00\"},"
                    + "{\"name\":\"Tarde\",\"start\":\"10:00\",\"end\":\"12:00\"}]";

    @Test
    @DisplayName("An auxiliary updates only its own clinic and another clinic is unaffected")
    void anAuxiliaryUpdatesOnlyItsOwnClinic() throws Exception {
        long clinicB = clinic("settings-b", "Clínica B");
        long clinicC = clinic("settings-c", "Clínica C");
        String token = token(clinicB, "settings-b", "AUXILIAR");

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Clínica B Actualizada", "America/Bogota", "#123456", ONE_SHIFT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("settings-b"))
                .andExpect(jsonPath("$.name").value("Clínica B Actualizada"))
                .andExpect(jsonPath("$.schedule[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.schedule[0].shifts[0].start").value("09:00"))
                .andExpect(jsonPath("$.schedule[0].shifts.length()").value(1))
                .andExpect(jsonPath("$.reminderTimes.dayBefore").value("19:00"))
                .andExpect(jsonPath("$.reminderTimes.sameDay").value("09:00"))
                .andExpect(jsonPath("$.branding.primaryColor").value("#123456"));

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Clínica B Actualizada"));

        mockMvc.perform(get("/api/v1/public/clinic").header("X-Clinic-Slug", "settings-c"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Clínica C"))
                .andExpect(jsonPath("$.schedule[0].shifts[0].start").value("08:00"));
    }

    @Test
    @DisplayName("An odontologist cannot read or write the clinic settings")
    void anOdontologistIsForbidden() throws Exception {
        long clinicId = clinic("settings-d", "Clínica D");
        String token = token(clinicId, "settings-d", "ODONTOLOGO");

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Intento", "America/Bogota", "#123456", ONE_SHIFT)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Invalid settings answer 400 with a Spanish message")
    void invalidSettingsAnswerBadRequest() throws Exception {
        long clinicId = clinic("settings-invalid", "Clínica Inválida");
        String token = token(clinicId, "settings-invalid", "AUXILIAR");
        String bearer = TenantTestSupport.bearer(token);

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Clínica", "Marte/Olimpo", "#123456", ONE_SHIFT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La zona horaria no es válida."));

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Clínica", "America/Bogota", "#123456", OVERLAPPING_SHIFTS)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Los turnos de un mismo día no pueden superponerse."));

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Clínica", "America/Bogota", "azul", ONE_SHIFT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El color primario debe tener el formato #RRGGBB."));

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Clínica", "America/Bogota", "#123456",
                                "[{\"name\":\"Mañana\",\"start\":\"12:00\",\"end\":\"09:00\"}]")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "La hora de fin debe ser posterior a la hora de inicio."));
    }

    @Test
    @DisplayName("CP-RNF02-03: stores and exposes the accent colour next to the primary one")
    void storesTheAccentColor() throws Exception {
        long clinicId = clinic("settings-accent", "Clínica Acento");
        String token = token(clinicId, "settings-accent", "AUXILIAR");
        String bearer = TenantTestSupport.bearer(token);

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithAccent(
                                "Clínica Acento", "America/Bogota", "#123456", "#ABCDEF", ONE_SHIFT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branding.primaryColor").value("#123456"))
                .andExpect(jsonPath("$.branding.accentColor").value("#ABCDEF"));

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branding.accentColor").value("#ABCDEF"));

        mockMvc.perform(get("/api/v1/public/clinic").header("X-Clinic-Slug", "settings-accent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branding.accentColor").value("#ABCDEF"));
    }

    @Test
    @DisplayName("CP-RNF02-03: rejects an accent colour that is not #RRGGBB")
    void invalidAccentColorAnswersBadRequest() throws Exception {
        long clinicId = clinic("settings-accent-bad", "Clínica Acento Inválida");
        String token = token(clinicId, "settings-accent-bad", "AUXILIAR");

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithAccent(
                                "Clínica Acento Inválida", "America/Bogota", "#123456", "azul", ONE_SHIFT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "El color de acento debe tener el formato #RRGGBB."));
    }

    @Test
    @DisplayName("Changing the schedule keeps the appointments already booked")
    void changingTheScheduleKeepsTheAppointments() throws Exception {
        long clinicId = clinic("settings-e", "Clínica E");
        long[] ids = new long[4];
        inClinic(clinicId, () -> {
            ids[0] = TenantTestSupport.createDentist(db, clinicId, "Dr. E");
            ids[1] = TenantTestSupport.createProcedure(db, clinicId, "Limpieza E", 30);
            ids[2] = TenantTestSupport.createPatient(db, clinicId, "Paciente E", TenantTestSupport.uniquePhone());
            ids[3] = TenantTestSupport.createAppointment(
                    db, clinicId, ids[2], ids[0], ids[1],
                    LocalDate.of(2026, 11, 2), LocalTime.of(9, 0), "SE-1", "PENDIENTE");
        });
        String token = token(clinicId, "settings-e", "AUXILIAR");

        mockMvc.perform(put("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Clínica E", "America/Bogota", "#654321", ONE_SHIFT)))
                .andExpect(status().isOk());

        Long appointments = TenantContext.callWith(clinicId, () -> db.queryForObject(
                "select count(*) from citas where id_cita = ?", Long.class, ids[3]));
        assertThat(appointments).isEqualTo(1);
    }
}
