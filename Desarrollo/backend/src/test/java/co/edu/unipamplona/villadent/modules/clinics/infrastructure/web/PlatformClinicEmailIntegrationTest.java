package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * S4: the platform screen stores the SMTP credentials of one clinic. Only PLATAFORMA
 * reaches the endpoint, the application password never travels back, and a rejected
 * body names the field in Spanish.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
class PlatformClinicEmailIntegrationTest {

    private static final String PASSWORD = "clave-segura";
    private static final String SECRET = "abcd efgh ijkl mnop";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private JdbcTemplate db;

    private String platformToken;
    private String auxiliarToken;
    private long clinicId;

    @BeforeEach
    void setUp() throws Exception {
        platformToken = platformLogin();
        clinicId = TenantTestSupport.createClinic(db, "correo-check", "Correo control", true);
        String email = TenantTestSupport.uniqueEmail("auxiliar");
        TenantTestSupport.createUser(
                db, clinicId, "Auxiliar de prueba", email, passwordHasher.hash(PASSWORD), "AUXILIAR");
        auxiliarToken = TenantTestSupport.login(mockMvc, "correo-check", email, PASSWORD);
    }

    private String platformLogin() throws Exception {
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create("Administrador de plataforma", email,
                passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
        return TenantTestSupport.login(mockMvc, null, email, PASSWORD);
    }

    @Test
    @DisplayName("The platform stores the SMTP credentials and the answer never carries the secret")
    void thePlatformStoresTheCredentialsWithoutReturningTheSecret() throws Exception {
        String body = mockMvc.perform(put("/api/v1/platform/clinics/{id}/email", clinicId)
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clinicId").value(clinicId))
                .andExpect(jsonPath("$.host").value("smtp.gmail.com"))
                .andExpect(jsonPath("$.port").value(587))
                .andExpect(jsonPath("$.user").value("clinica@villadent.co"))
                .andExpect(jsonPath("$.sender").value("citas@villadent.co"))
                .andExpect(jsonPath("$.senderName").value("Villadent"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.secret").doesNotExist())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).doesNotContain(SECRET);
        byte[] stored = db.queryForObject(
                "SELECT secreto_cifrado FROM credenciales_correo WHERE id_clinica = ?",
                byte[].class, clinicId);
        assertThat(new String(stored, StandardCharsets.UTF_8)).doesNotContain(SECRET);
    }

    @Test
    @DisplayName("An auxiliary of the clinic is forbidden from the platform email screen")
    void anAuxiliaryIsForbidden() throws Exception {
        mockMvc.perform(put("/api/v1/platform/clinics/{id}/email", clinicId)
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(auxiliarToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("An anonymous request is unauthorized")
    void anonymousIsUnauthorized() throws Exception {
        mockMvc.perform(put("/api/v1/platform/clinics/{id}/email", clinicId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A blank SMTP server is a bad request with the Spanish message")
    void aBlankHostIsABadRequest() throws Exception {
        mockMvc.perform(put("/api/v1/platform/clinics/{id}/email", clinicId)
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "host": "   ",
                                  "port": 587,
                                  "user": "clinica@villadent.co",
                                  "secret": "%s",
                                  "sender": "citas@villadent.co"
                                }
                                """.formatted(SECRET)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.detail").value("El servidor SMTP es obligatorio."));
    }

    @Test
    @DisplayName("A clinic that does not exist answers not found and stores nothing")
    void anUnknownClinicIsNotFound() throws Exception {
        long missing = 9_999_999L;

        mockMvc.perform(put("/api/v1/platform/clinics/{id}/email", missing)
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No se encontró la clínica."));

        assertThat(db.queryForObject(
                "SELECT count(*) FROM credenciales_correo WHERE id_clinica = ?",
                Integer.class, missing)).isZero();
    }

    @Test
    @DisplayName("The WhatsApp credentials endpoint next to it keeps answering without the token")
    void theWhatsAppEndpointIsUnchanged() throws Exception {
        mockMvc.perform(put("/api/v1/platform/clinics/{id}/whatsapp", clinicId)
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumberId": "1099%s",
                                  "businessNumber": "573001112233",
                                  "token": "EAAB-secreto",
                                  "reminderTemplate": "recordatorio_cita"
                                }
                                """.formatted(UUID.randomUUID().toString().substring(0, 8))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessNumber").value("573001112233"))
                .andExpect(jsonPath("$.templateLanguage").value("es"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    private static String validBody() {
        return """
                {
                  "host": "smtp.gmail.com",
                  "port": 587,
                  "user": "clinica@villadent.co",
                  "secret": "%s",
                  "sender": "citas@villadent.co",
                  "senderName": "Villadent"
                }
                """.formatted(SECRET);
    }
}
