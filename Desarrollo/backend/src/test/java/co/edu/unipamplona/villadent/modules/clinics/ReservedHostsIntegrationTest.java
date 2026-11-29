package co.edu.unipamplona.villadent.modules.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.tenancy.ReservedHosts;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import java.util.List;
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

/**
 * CP-RF14-19. A blank {@code APP_PLATFORM_RESERVED_HOSTS} must not disable the
 * reserved hosts: the registration validation and the request routing must treat
 * the reserved proxy host exactly as they do with the variable not defined.
 *
 * <p>{@code app.platform.reserved-hosts=} is what a blank environment variable
 * resolves to, because {@code application.properties} maps the variable to that
 * property with an empty fallback and one shared default fills the gap.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.platform.reserved-hosts="
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class ReservedHostsIntegrationTest {

    /** The proxy host reserved on every environment unless the variable overrides it. */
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
        TenantTestSupport.createClinic(db, "reservados-vacia", "Reservados Variable Vacía", true);
    }

    @Test
    @DisplayName("CP-RF14-19: with APP_PLATFORM_RESERVED_HOSTS blank the default reserved host is still rejected as a custom domain")
    void blankVariableStillRejectsTheDefaultReservedHostAsACustomDomain() throws Exception {
        long clinicId = clinicId("reservados-vacia");

        mockMvc.perform(patch("/api/v1/platform/clinics/{id}", clinicId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customDomain\":\"" + PROXY_HOST + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CLINIC_SETTINGS"))
                .andExpect(jsonPath("$.detail").value("El dominio personalizado no es válido."));

        Integer storedDomains = db.queryForObject(
                "select count(*) from dominios_clinica where id_clinica = ?", Integer.class, clinicId);
        assertThat(storedDomains).isZero();
    }

    @Test
    @DisplayName("CP-RF14-19: with APP_PLATFORM_RESERVED_HOSTS blank the default reserved host still resolves the default clinic")
    void blankVariableStillRoutesTheDefaultReservedHostToTheDefaultClinic() throws Exception {
        // A stale, unverified row owned by another clinic must not turn the
        // reserved host into that clinic's site.
        long clinicId = TenantTestSupport.createClinic(
                db, "reservados-ruta", "Reservados Ruta", true);
        db.update("delete from dominios_clinica where dominio = ?", PROXY_HOST);
        db.update("insert into dominios_clinica (dominio, id_clinica, verificado) values (?, ?, false)",
                PROXY_HOST, clinicId);

        mockMvc.perform(get("/api/v1/public/clinic").header(HttpHeaders.HOST, PROXY_HOST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("villadent"));
    }

    @Test
    @DisplayName("CP-RF14-19: an unset or blank variable keeps the system default and an explicit list replaces it")
    void unsetAndBlankKeepTheSystemDefaultWhileAnExplicitListReplacesIt() {
        List<String> systemDefault = List.of(PROXY_HOST);

        assertThat(ReservedHosts.resolve(null)).isEqualTo(systemDefault);
        assertThat(ReservedHosts.resolve("")).isEqualTo(systemDefault);
        assertThat(ReservedHosts.resolve("  ,  ")).isEqualTo(systemDefault);

        assertThat(ReservedHosts.resolve(" Ejemplo-Media.test:8443 , otro.example.test "))
                .isEqualTo(List.of("ejemplo-media.test", "otro.example.test"));
    }

    private long clinicId(String slug) {
        return db.queryForObject("select id_clinica from clinicas where slug = ?", Long.class, slug);
    }

    private String platformLogin() throws Exception {
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create(
                "Administrador de plataforma", email, passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
        return TenantTestSupport.login(mockMvc, null, email, PASSWORD);
    }
}
