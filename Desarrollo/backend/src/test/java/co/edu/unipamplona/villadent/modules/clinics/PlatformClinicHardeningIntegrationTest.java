package co.edu.unipamplona.villadent.modules.clinics;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.platform.reserved-hosts=rpi-edge-node.taile6a422.ts.net"
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class PlatformClinicHardeningIntegrationTest {

    private static final String PLATFORM_DOMAIN = "agendapro.co";
    private static final String PROXY_HOST = "rpi-edge-node.taile6a422.ts.net";
    private static final String PASSWORD = "clave-segura";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private JdbcTemplate db;

    private String platformToken;

    @BeforeEach
    void setUp() throws Exception {
        platformToken = platformLogin();
        TenantTestSupport.createClinic(db, "dominio-a", "Clínica Dominio A", true);
        TenantTestSupport.createClinic(db, "dominio-b", "Clínica Dominio B", true);
    }

    @Test
    void reservedSlugsAreRejectedOnCreate() throws Exception {
        for (String slug : new String[] {"admin", "www", "localhost", "api"}) {
            mockMvc.perform(post("/api/v1/platform/clinics")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(clinicBody(slug, "nuevo-" + slug + "@example.com")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_CLINIC_SETTINGS"))
                    .andExpect(jsonPath("$.detail").value(containsString("identificador")));
        }
    }

    @Test
    void assistantEmailOver255CharactersIsRejectedAsBadRequest() throws Exception {
        String longEmail = "a".repeat(300) + "@example.com";
        mockMvc.perform(post("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clinicBody("correo-largo", longEmail)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void platformDomainItsSubdomainsAdminAndReservedHostsAreRejected() throws Exception {
        long clinicId = TenantTestSupport.createClinic(db, "reservados-prueba", "Reservados", true);
        for (String domain : new String[] {
                PLATFORM_DOMAIN,
                "villadent." + PLATFORM_DOMAIN,
                "admin." + PLATFORM_DOMAIN,
                "localhost",
                PROXY_HOST,
                "www." + PROXY_HOST}) {
            mockMvc.perform(patch("/api/v1/platform/clinics/{id}", clinicId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"customDomain\":\"" + domain + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_CLINIC_SETTINGS"));
        }
        Integer rows = db.queryForObject(
                "select count(*) from dominios_clinica where id_clinica = ?", Integer.class, clinicId);
        org.assertj.core.api.Assertions.assertThat(rows).isZero();
    }

    @Test
    void schemePortPathAndIpAddressesAreRejected() throws Exception {
        long clinicId = clinicId("dominio-a");
        for (String domain : new String[] {
                "https://dominio-a.com",
                "dominio-a.com:443",
                "dominio-a.com/ruta",
                "127.0.0.1",
                "1.2.3.4"}) {
            mockMvc.perform(patch("/api/v1/platform/clinics/{id}", clinicId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"customDomain\":\"" + domain + "\"}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void aDomainOwnedByAnotherClinicIsAConflictAndRowsStayUnchanged() throws Exception {
        long clinicA = clinicId("dominio-a");
        long clinicB = clinicId("dominio-b");
        registerDomain(clinicA, "www.dominio-a.com");

        mockMvc.perform(patch("/api/v1/platform/clinics/{id}", clinicB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customDomain\":\"WWW.Dominio-A.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CLINIC_DOMAIN_TAKEN"));

        Long owner = db.queryForObject(
                "select id_clinica from dominios_clinica where dominio = 'www.dominio-a.com'",
                Long.class);
        org.assertj.core.api.Assertions.assertThat(owner).isEqualTo(clinicA);
        Integer rowsB = db.queryForObject(
                "select count(*) from dominios_clinica where id_clinica = ?", Integer.class, clinicB);
        org.assertj.core.api.Assertions.assertThat(rowsB).isZero();
    }

    @Test
    void aClinicCanReRegisterItsOwnEarlierDomain() throws Exception {
        long clinicId = clinicId("dominio-a");
        registerDomain(clinicId, "www.dominio-a.com");
        registerDomain(clinicId, "www.dominio-a-2.com");

        mockMvc.perform(patch("/api/v1/platform/clinics/{id}", clinicId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customDomain\":\"WWW.Dominio-A.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customDomain").value("www.dominio-a.com"));

        Boolean verified = db.queryForObject(
                "select verificado from dominios_clinica where dominio = 'www.dominio-a.com'",
                Boolean.class);
        org.assertj.core.api.Assertions.assertThat(verified).isTrue();
    }

    @Test
    void aStaleUnverifiedReservedHostStillFallsBackToTheDefaultClinic() throws Exception {
        long clinicId = clinicId("dominio-a");
        db.update("insert into dominios_clinica (dominio, id_clinica, verificado) values (?, ?, false)",
                PROXY_HOST, clinicId);

        mockMvc.perform(get("/api/v1/public/clinic").header(HttpHeaders.HOST, PROXY_HOST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("villadent"));
    }

    private void registerDomain(long clinicId, String domain) throws Exception {
        mockMvc.perform(patch("/api/v1/platform/clinics/{id}", clinicId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customDomain\":\"" + domain + "\"}"))
                .andExpect(status().isOk());
    }

    private long clinicId(String slug) {
        return db.queryForObject("select id_clinica from clinicas where slug = ?", Long.class, slug);
    }

    private String clinicBody(String slug, String assistantEmail) {
        return """
                {"slug":"%s","name":"Clínica %s","shortName":"Corta","timeZone":"America/Bogota",
                 "countryCode":"57","appointmentPrefix":"XX",
                 "firstAssistant":{"name":"Auxiliar","email":"%s","password":"%s"}}
                """.formatted(slug, slug, assistantEmail, PASSWORD);
    }

    private String platformLogin() throws Exception {
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create(
                "Administrador de plataforma", email, passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
        return TenantTestSupport.login(mockMvc, null, email, PASSWORD);
    }
}
