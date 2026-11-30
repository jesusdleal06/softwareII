package co.edu.unipamplona.villadent.modules.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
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
import org.springframework.test.web.servlet.MvcResult;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class PlatformClinicIntegrationTest {

    private static final String ASSISTANT_EMAIL = "demo2-auxiliar@demo2.co";
    private static final String ASSISTANT_PASSWORD = "clave-segura";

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

    @BeforeEach
    void setUp() throws Exception {
        platformToken = platformLogin();
        long clinicOne = TenantTestSupport.createClinic(db, "villadent-check", "Villadent control", true);
        String email = TenantTestSupport.uniqueEmail("auxiliar");
        TenantTestSupport.createUser(
                db, clinicOne, "Auxiliar de prueba", email, passwordHasher.hash(ASSISTANT_PASSWORD), "AUXILIAR");
        auxiliarToken = TenantTestSupport.login(mockMvc, "villadent-check", email, ASSISTANT_PASSWORD);
    }

    private String platformLogin() throws Exception {
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create("Administrador de plataforma", email,
                passwordHasher.hash(ASSISTANT_PASSWORD), Role.PLATAFORMA));
        return TenantTestSupport.login(mockMvc, null, email, ASSISTANT_PASSWORD);
    }

    @Test
    @DisplayName("CP-RF14-12: the platform creates demo2 with its first auxiliary, who signs in on the new host")
    void thePlatformCreatesClinicAndItsFirstAuxiliary() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug": "demo2",
                                  "name": "Clínica Demo Dos",
                                  "shortName": "Demo Dos",
                                  "timeZone": "America/Bogota",
                                  "countryCode": "57",
                                  "appointmentPrefix": "D2",
                                  "firstAssistant": {
                                    "name": "Auxiliar Demo Dos",
                                    "email": "%s",
                                    "password": "%s"
                                  }
                                }
                                """.formatted(ASSISTANT_EMAIL, ASSISTANT_PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("demo2"))
                .andExpect(jsonPath("$.name").value("Clínica Demo Dos"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();
        assertThat((Object) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).isNotNull();

        String token = TenantTestSupport.login(
                mockMvc, "demo2", ASSISTANT_EMAIL, ASSISTANT_PASSWORD);

        mockMvc.perform(get("/api/v1/clinic/settings")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("demo2"))
                .andExpect(jsonPath("$.schedule[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.schedule[0].shifts[0].start").value("08:00"))
                .andExpect(jsonPath("$.reminderTimes.dayBefore").value("18:00"));

        mockMvc.perform(get("/api/v1/public/clinic").header("X-Clinic-Slug", "demo2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("demo2"))
                .andExpect(jsonPath("$.name").value("Clínica Demo Dos"));
    }

    @Test
    @DisplayName("CP-RF14-12: a repeated slug answers 409 and creates nothing")
    void aRepeatedSlugIsAConflict() throws Exception {
        mockMvc.perform(post("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug": "villadent",
                                  "name": "Otra Villadent",
                                  "shortName": "Otra",
                                  "timeZone": "America/Bogota",
                                  "countryCode": "57",
                                  "appointmentPrefix": "OV",
                                  "firstAssistant": {
                                    "name": "Auxiliar Duplicado",
                                    "email": "duplicado-%s@villadent.co",
                                    "password": "clave-segura"
                                  }
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CLINIC_SLUG_TAKEN"));
    }

    // S1 (decisión del humano, 2026-11-30): el proyecto se acota a Colombia, así que el
    // alta ya no pregunta la zona horaria ni el prefijo telefónico y toda clínica nace
    // con los valores del país. Las columnas siguen en la base.
    @Test
    @DisplayName("S1: a clinic created without a time zone or a country code is stored as Colombian")
    void aClinicCreatedWithoutTimeZoneOrCountryCodeIsStoredAsColombian() throws Exception {
        String slug = "sin-zona-" + UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(post("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug": "%s",
                                  "name": "Clínica Sin Zona",
                                  "shortName": "Sin Zona",
                                  "appointmentPrefix": "SZ",
                                  "firstAssistant": {
                                    "name": "Auxiliar Sin Zona",
                                    "email": "auxiliar-%s@villadent.co",
                                    "password": "clave-segura"
                                  }
                                }
                                """.formatted(slug, UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(slug))
                .andExpect(jsonPath("$.timeZone").value("America/Bogota"))
                .andExpect(jsonPath("$.countryCode").value("57"));

        assertStoredAsColombian(slug);
    }

    @Test
    @DisplayName("S1: an explicit time zone and country code are ignored: the clinic is still Colombian")
    void anExplicitTimeZoneAndCountryCodeAreIgnored() throws Exception {
        String slug = "otro-pais-" + UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(post("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug": "%s",
                                  "name": "Clínica Otro País",
                                  "shortName": "Otro País",
                                  "timeZone": "Europe/Madrid",
                                  "countryCode": "34",
                                  "appointmentPrefix": "OP",
                                  "firstAssistant": {
                                    "name": "Auxiliar Otro País",
                                    "email": "auxiliar-%s@villadent.co",
                                    "password": "clave-segura"
                                  }
                                }
                                """.formatted(slug, UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeZone").value("America/Bogota"))
                .andExpect(jsonPath("$.countryCode").value("57"));

        assertStoredAsColombian(slug);
    }

    @Test
    @DisplayName("S1: an old request that still sends both fields creates the clinic without failing")
    void anOldRequestThatStillSendsBothFieldsStillCreatesTheClinic() throws Exception {
        String slug = "cliente-viejo-" + UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(post("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug": "%s",
                                  "name": "Clínica Cliente Viejo",
                                  "shortName": "Cliente Viejo",
                                  "timeZone": "America/Bogota",
                                  "countryCode": "57",
                                  "appointmentPrefix": "CV",
                                  "firstAssistant": {
                                    "name": "Auxiliar Cliente Viejo",
                                    "email": "auxiliar-%s@villadent.co",
                                    "password": "clave-segura"
                                  }
                                }
                                """.formatted(slug, UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(slug));

        assertStoredAsColombian(slug);
    }

    /** S1: the two columns stay in the database and the create endpoint always fills them. */
    private void assertStoredAsColombian(String slug) {
        assertThat(db.queryForObject(
                        "select zona_horaria from clinicas where slug = ?", String.class, slug))
                .isEqualTo("America/Bogota");
        assertThat(db.queryForObject(
                        "select codigo_pais from clinicas where slug = ?", String.class, slug))
                .isEqualTo("57");
    }

    @Test
    @DisplayName("CP-RF14-13: an auxiliary is forbidden from the platform routes")
    void anAuxiliaryCannotUseThePlatformRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(auxiliarToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("CP-RF14-13: an anonymous request answers 401 on the platform routes")
    void anonymousCannotUseThePlatformRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/platform/clinics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A first assistant name longer than the column is a bad request, not a server error")
    void aTooLongFirstAssistantNameIsABadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug": "nombre-largo-%s",
                                  "name": "Clínica Nombre Largo",
                                  "shortName": "Larga",
                                  "timeZone": "America/Bogota",
                                  "countryCode": "57",
                                  "appointmentPrefix": "NL",
                                  "firstAssistant": {
                                    "name": "%s",
                                    "email": "largo-%s@villadent.co",
                                    "password": "clave-segura"
                                  }
                                }
                                """.formatted(UUID.randomUUID().toString().substring(0, 8),
                                "a".repeat(256), UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.detail").value("El nombre del auxiliar no puede superar 255 caracteres."));
    }
}
