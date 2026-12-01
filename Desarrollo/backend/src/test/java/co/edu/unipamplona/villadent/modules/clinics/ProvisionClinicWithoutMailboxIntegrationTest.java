package co.edu.unipamplona.villadent.modules.clinics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.EmailVerificationTestConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.email.CapturingJavaMailSenderFactory;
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

/**
 * S5, the anti-lockout half of the rule: with neither a clinic mailbox — the new clinic has
 * none yet — nor a platform mailbox configured, the first auxiliary of a clinic created
 * from the panel is born verified and nothing is sent, because there would be no way for
 * its owner to confirm the address.
 */
@Import({TestcontainersConfiguration.class, EmailVerificationTestConfiguration.class})
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class ProvisionClinicWithoutMailboxIntegrationTest {

    private static final String PASSWORD = "clave-segura";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private JdbcTemplate db;

    @Autowired
    private CapturingJavaMailSenderFactory transport;

    private String platformToken;

    @BeforeEach
    void setUp() throws Exception {
        transport.clear();
        String email = "plataforma-" + UUID.randomUUID() + "@agendapro.co";
        users.save(User.create("Administrador de plataforma", email,
                passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
        platformToken = TenantTestSupport.login(mockMvc, null, email, PASSWORD);
    }

    @Test
    @DisplayName("S5: without any mailbox the first auxiliary is born verified and nothing is sent")
    void theFirstAssistantIsBornVerifiedAndNothingIsSent() throws Exception {
        String slug = "sin-buzon-" + UUID.randomUUID().toString().substring(0, 8);
        String email = "auxiliar-" + UUID.randomUUID() + "@nueva.test";

        MvcResult created = mockMvc.perform(post("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, TenantTestSupport.bearer(platformToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug": "%s",
                                  "name": "Clínica sin buzón",
                                  "shortName": "Sin buzón",
                                  "appointmentPrefix": "SB",
                                  "firstAssistant": {
                                    "name": "Auxiliar Sin Buzón",
                                    "email": "%s",
                                    "password": "%s"
                                  }
                                }
                                """.formatted(slug, email, PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invitationDelivered").value(true))
                .andReturn();
        long clinicId = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        assertThat(db.queryForObject(
                        "SELECT count(*) FROM usuarios WHERE correo = ? AND correo_verificado_en IS NOT NULL",
                        Integer.class, email))
                .as("without a mailbox there is no way to become verified, so nobody is locked out")
                .isEqualTo(1);
        assertThat(db.queryForObject(
                        "SELECT count(*) FROM tokens_verificacion_correo WHERE id_clinica = ?",
                        Integer.class, clinicId))
                .as("no token is issued when there is no mailbox")
                .isZero();
        assertThat(transport.count()).as("no mail leaves without a mailbox").isZero();

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Clinic-Slug", slug)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }
}
