package co.edu.unipamplona.villadent.modules.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.EmailVerificationTestConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSecrets;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.email.CapturingJavaMailSenderFactory;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import com.jayway.jsonpath.JsonPath;
import jakarta.mail.internet.MimeMessage;
import java.util.Map;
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
import org.springframework.test.web.servlet.ResultActions;

/**
 * S5: creating a clinic from the administrator panel no longer exempts its first
 * auxiliary. With the mailbox of the platform — the account of the SaaS — configured, the
 * account is born pending, the confirmation link leaves from that account (the new clinic
 * has no mailbox yet) and its token belongs to the new clinic, so the link verifies the
 * account and only then does the login work.
 */
@Import({TestcontainersConfiguration.class, EmailVerificationTestConfiguration.class})
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false",
        "app.email.platform.user=plataforma@agendapro.test",
        "app.email.platform.password=secreto-de-aplicacion",
        "app.email.platform.sender=no-reply@agendapro.co",
        "app.email.platform.sender-name=AgendaPro"
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class PlatformMailboxProvisionIntegrationTest {

    private static final String PASSWORD = "clave-segura";
    private static final String PLATFORM_SENDER = "no-reply@agendapro.co";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private JdbcTemplate db;

    @Autowired
    private EmailVerificationSecrets secrets;

    @Autowired
    private CapturingJavaMailSenderFactory transport;

    private String platformToken;

    @BeforeEach
    void setUp() throws Exception {
        transport.clear();
        platformToken = platformLogin();
    }

    private String platformLogin() throws Exception {
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create("Administrador de plataforma", email,
                passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
        return TenantTestSupport.login(mockMvc, null, email, PASSWORD);
    }

    private ResultActions createClinic(String slug, String assistantEmail) throws Exception {
        return mockMvc.perform(post("/api/v1/platform/clinics")
                .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "slug": "%s",
                          "name": "Clínica con correo del SaaS",
                          "shortName": "Correo SaaS",
                          "appointmentPrefix": "CS",
                          "firstAssistant": {
                            "name": "Auxiliar Nueva",
                            "email": "%s",
                            "password": "%s"
                          }
                        }
                        """.formatted(slug, assistantEmail, PASSWORD)));
    }

    private ResultActions loginAttempt(String slug, String email) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .header("X-Clinic-Slug", slug)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, PASSWORD)));
    }

    private Map<String, Object> storedAssistant(String email) {
        return db.queryForMap("""
                SELECT id_clinica, correo_verificado_en FROM usuarios WHERE correo = ?
                """, email);
    }

    private int tokensOf(long clinicId) {
        Integer total = db.queryForObject(
                "SELECT count(*) FROM tokens_verificacion_correo WHERE id_clinica = ?",
                Integer.class, clinicId);
        return total == null ? 0 : total;
    }

    @Test
    @DisplayName("S5: the first auxiliary is born pending and its link leaves from the platform account")
    void theFirstAssistantIsBornPendingAndGetsTheLinkFromThePlatform() throws Exception {
        String slug = "saas-" + UUID.randomUUID().toString().substring(0, 8);
        String email = "auxiliar-" + UUID.randomUUID() + "@nueva.test";

        MvcResult created = createClinic(slug, email)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(slug))
                .andExpect(jsonPath("$.invitationDelivered").value(true))
                .andReturn();
        long clinicId = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        Map<String, Object> assistant = storedAssistant(email);
        assertThat(assistant.get("correo_verificado_en"))
                .as("a mailbox can deliver the link, so the account must confirm it")
                .isNull();
        assertThat(((Number) assistant.get("id_clinica")).longValue()).isEqualTo(clinicId);

        assertThat(transport.count()).as("exactly one mail leaves").isEqualTo(1);
        MimeMessage message = transport.latestTo(email).orElseThrow();
        assertThat(message.getSubject()).isEqualTo("Verifica tu correo");
        assertThat(message.getFrom()[0].toString()).contains(PLATFORM_SENDER);

        String rawToken = CapturingJavaMailSenderFactory.tokenOf(message);
        assertThat(tokensOf(clinicId))
                .as("the token belongs to the new clinic, the one the platform panel does not have in context")
                .isEqualTo(1);
        assertThat(db.queryForObject(
                        "SELECT id_clinica FROM tokens_verificacion_correo WHERE hash_token = ?",
                        Long.class, secrets.hash(rawToken)))
                .isEqualTo(clinicId);
    }

    @Test
    @DisplayName("S5: the pending first auxiliary cannot sign in until the link confirms the address")
    void thePendingFirstAssistantCannotSignInUntilTheLinkIsOpened() throws Exception {
        String slug = "saas-" + UUID.randomUUID().toString().substring(0, 8);
        String email = "auxiliar-" + UUID.randomUUID() + "@nueva.test";
        createClinic(slug, email).andExpect(status().isCreated());
        String rawToken = transport.latestTokenTo(email).orElseThrow();

        loginAttempt(slug, email)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"))
                .andExpect(jsonPath("$.detail").value("Debes verificar tu correo antes de ingresar."));

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .header("X-Clinic-Slug", slug)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\"}".formatted(rawToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.verified").value(true));

        loginAttempt(slug, email)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    @DisplayName("R1/R3/R4: la invitación caducada se reemite desde el panel y la clínica no queda sin acceso")
    void thePlatformReissuesAnInvitationThatExpired() throws Exception {
        String slug = "rec-" + UUID.randomUUID().toString().substring(0, 8);
        String email = "auxiliar-" + UUID.randomUUID() + "@nueva.test";

        MvcResult created = createClinic(slug, email).andExpect(status().isCreated()).andReturn();
        long clinicId = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        // La invitación original se perdió: su enlace caducó antes de abrirse.
        db.update("UPDATE tokens_verificacion_correo SET expira_en = now() - interval '1 hour' "
                + "WHERE id_clinica = ?", clinicId);
        String expired = transport.latestTokenTo(email).orElseThrow();
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .header("X-Clinic-Slug", slug)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\"}".formatted(expired)))
                .andExpect(status().isBadRequest());

        // La única salida es el panel de plataforma: sin él, la clínica no tendría a nadie dentro.
        // El reenvío resuelve solo al auxiliar pendiente, así que basta el id de la clínica.
        mockMvc.perform(post("/api/v1/platform/clinics/%d/assistant/verification".formatted(clinicId))
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isNoContent());

        assertThat(tokensOf(clinicId)).isEqualTo(2);
        String fresh = transport.latestTokenTo(email).orElseThrow();
        assertThat(fresh).isNotEqualTo(expired);
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .header("X-Clinic-Slug", slug)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\"}".formatted(fresh)))
                .andExpect(status().isOk());

        loginAttempt(slug, email).andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        // Reemitir para una cuenta ya confirmada no tiene sentido y se rechaza.
        mockMvc.perform(post("/api/v1/platform/clinics/%d/assistant/verification".formatted(clinicId))
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_VERIFIED"));
    }

    @Test
    @DisplayName("R3/R4: un envío rechazado no pierde la clínica y el reenvío la recupera con solo su id")
    void anUndeliveredInvitationLeavesTheClinicCreatedAndTheResendRecoversIt() throws Exception {
        String slug = "sin-entrega-" + UUID.randomUUID().toString().substring(0, 8);
        String email = "auxiliar-" + UUID.randomUUID() + "@nueva.test";

        // El buzón de la plataforma rechaza la invitación del alta.
        transport.refuseSends(true);
        MvcResult created;
        try {
            created = createClinic(slug, email)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.slug").value(slug))
                    .andExpect(jsonPath("$.invitationDelivered").value(false))
                    .andReturn();
        } finally {
            transport.refuseSends(false);
        }
        long clinicId = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        // La clínica y su auxiliar existen: la entrega no revierte el alta.
        Map<String, Object> assistant = storedAssistant(email);
        assertThat(((Number) assistant.get("id_clinica")).longValue()).isEqualTo(clinicId);
        assertThat(assistant.get("correo_verificado_en"))
                .as("la cuenta sigue pendiente hasta que salga un enlace")
                .isNull();
        assertThat(transport.count()).as("el transporte rechazó todo, nada salió").isZero();

        // Reintentar el alta no es el camino (el slug ya está tomado); el reenvío usa el id.
        createClinic(slug, email)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CLINIC_SLUG_TAKEN"));

        mockMvc.perform(post("/api/v1/platform/clinics/%d/assistant/verification".formatted(clinicId))
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isNoContent());

        assertThat(transport.count()).as("ahora sí sale un enlace").isEqualTo(1);
        String fresh = transport.latestTokenTo(email).orElseThrow();
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .header("X-Clinic-Slug", slug)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\"}".formatted(fresh)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        loginAttempt(slug, email).andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    @DisplayName("R4: el reenvío responde 404 cuando la clínica todavía no tiene auxiliar")
    void theResendAnswers404WhenTheClinicHasNoAssistant() throws Exception {
        long clinicId = TenantTestSupport.createClinic(db,
                "sin-auxiliar-" + UUID.randomUUID().toString().substring(0, 8),
                "Clínica sin auxiliar", true);

        mockMvc.perform(post("/api/v1/platform/clinics/%d/assistant/verification".formatted(clinicId))
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        assertThat(transport.count()).as("sin auxiliar no hay a quién escribirle").isZero();
    }
}
