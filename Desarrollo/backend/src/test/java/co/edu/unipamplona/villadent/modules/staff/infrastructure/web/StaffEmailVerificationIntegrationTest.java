package co.edu.unipamplona.villadent.modules.staff.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import co.edu.unipamplona.villadent.modules.users.ClinicMailboxFixture;
import co.edu.unipamplona.villadent.modules.users.EmailVerificationTestConfiguration;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.email.CapturingJavaMailSenderFactory;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import co.edu.unipamplona.villadent.support.TenantTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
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
 * S5: an auxiliary resends the confirmation link of one account of their own clinic.
 * Another clinic's account is not found, an already verified one is a conflict and an
 * odontólogo never reaches the endpoint.
 */
@Import({TestcontainersConfiguration.class, EmailVerificationTestConfiguration.class})
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class StaffEmailVerificationIntegrationTest {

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
    private ClinicRepository clinics;

    @Autowired
    private CredentialCipher cipher;

    @Autowired
    private GetClinicEmailCredentialsUseCase credentials;

    @Autowired
    private CapturingJavaMailSenderFactory transport;

    @Autowired
    private Clock clock;

    @AfterEach
    void tearDown() {
        ClinicMailboxFixture.remove(db, credentials);
        transport.clear();
    }

    private String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@villadent.co";
    }

    private User staff(Role role) {
        return users.save(User.createVerified(
                "Persona de prueba " + role, uniqueEmail(role.name().toLowerCase()),
                passwordHasher.hash(PASSWORD), role, ClinicMailboxFixture.CLINIC_ID, clock.instant()));
    }

    private String token(User user) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(user.email(), PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    /** Creates a pending account of clinic 1 through the API, with the mailbox active. */
    private long pendingAccount(String bearer, String email) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/staff")
                        .header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Persona pendiente","email":"%s","password":"%s","role":"AUXILIAR"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn();
        Number id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    @Test
    @DisplayName("S5: an AUXILIAR resends the link and the new token confirms the account")
    void anAuxiliarResendsTheLink() throws Exception {
        ClinicMailboxFixture.store(clinics, cipher, credentials, true);
        String bearer = "Bearer " + token(staff(Role.AUXILIAR));
        String email = uniqueEmail("reenvio");
        long userId = pendingAccount(bearer, email);
        String firstToken = transport.latestTokenTo(email).orElseThrow();
        transport.clear();

        mockMvc.perform(post("/api/v1/staff/{id}/verify-email", userId)
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.sent").value(true));

        assertThat(transport.count()).isEqualTo(1);
        String secondToken = transport.latestTokenTo(email).orElseThrow();
        assertThat(secondToken).isNotEqualTo(firstToken);

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\"}".formatted(secondToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));
    }

    @Test
    @DisplayName("S5: an odontólogo cannot resend a verification link")
    void anOdontologoCannotResend() throws Exception {
        ClinicMailboxFixture.store(clinics, cipher, credentials, true);
        String bearer = "Bearer " + token(staff(Role.AUXILIAR));
        long userId = pendingAccount(bearer, uniqueEmail("odg-target"));
        transport.clear();
        String odontologoBearer = "Bearer " + token(staff(Role.ODONTOLOGO));

        mockMvc.perform(post("/api/v1/staff/{id}/verify-email", userId)
                        .header(HttpHeaders.AUTHORIZATION, odontologoBearer))
                .andExpect(status().isForbidden());

        assertThat(transport.count()).isZero();
    }

    @Test
    @DisplayName("S5: an account of another clinic answers 404 and no link leaves")
    void anAccountOfAnotherClinicIsNotFound() throws Exception {
        ClinicMailboxFixture.store(clinics, cipher, credentials, true);
        String bearer = "Bearer " + token(staff(Role.AUXILIAR));
        long otherClinic = TenantTestSupport.createClinic(db, "correo-otra", "Otra clínica", true);
        long foreignUser = TenantTestSupport.createUser(
                db, otherClinic, "Auxiliar ajeno", uniqueEmail("ajeno"),
                passwordHasher.hash(PASSWORD), "AUXILIAR");
        transport.clear();

        mockMvc.perform(post("/api/v1/staff/{id}/verify-email", foreignUser)
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        assertThat(transport.count()).isZero();
    }

    @Test
    @DisplayName("S5: an already verified account is a conflict")
    void anAlreadyVerifiedAccountIsAConflict() throws Exception {
        ClinicMailboxFixture.store(clinics, cipher, credentials, true);
        User auxiliar = staff(Role.AUXILIAR);
        String bearer = "Bearer " + token(auxiliar);
        transport.clear();

        mockMvc.perform(post("/api/v1/staff/{id}/verify-email", auxiliar.id())
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_VERIFIED"))
                .andExpect(jsonPath("$.detail").value("El correo de este usuario ya está verificado."));

        assertThat(transport.count()).isZero();
    }

    @Test
    @DisplayName("S5: the resend needs a session")
    void theResendNeedsASession() throws Exception {
        mockMvc.perform(post("/api/v1/staff/{id}/verify-email", 1L))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
