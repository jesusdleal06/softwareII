package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import co.edu.unipamplona.villadent.modules.users.ClinicMailboxFixture;
import co.edu.unipamplona.villadent.modules.users.EmailVerificationTestConfiguration;
import co.edu.unipamplona.villadent.modules.users.MfaTestClient;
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
import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.ResultActions;

/**
 * RF15: the staff recover access through a one-use link sent by mail, change their own
 * password with the session open and let the platform hand out a temporary password.
 */
@Import({TestcontainersConfiguration.class, EmailVerificationTestConfiguration.class})
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false"
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class PasswordRecoveryIntegrationTest {

    private static final String PASSWORD = "clave-segura";
    private static final String NEW_PASSWORD = "clave-nueva-2026";
    private static final String CLINIC_SLUG = "villadent";
    private static final String FORGOT_MESSAGE =
            "Si el correo está registrado, te enviamos un enlace para restablecer la contraseña.";
    private static final String INVALID_TOKEN_MESSAGE =
            "El enlace para restablecer la contraseña venció o ya se usó. Solicita uno nuevo.";
    private static final String POLICY_MESSAGE = "La contraseña debe tener al menos 8 caracteres.";
    private static final String WRONG_PASSWORD_MESSAGE = "La contraseña actual no es correcta.";
    private static final String CHANGE_REQUIRED_MESSAGE = "Debes cambiar tu contraseña temporal.";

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
    private EmailVerificationSecrets secrets;

    @Autowired
    private CapturingJavaMailSenderFactory transport;

    @Autowired
    private Clock clock;

    @AfterEach
    void cleanUp() {
        ClinicMailboxFixture.remove(db, credentials);
        transport.clear();
    }

    private void withMailbox() {
        ClinicMailboxFixture.store(clinics, cipher, credentials, true);
    }

    private String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@villadent.co";
    }

    private User auxiliar() {
        return users.save(User.createVerified(
                "Auxiliar de prueba", uniqueEmail("auxiliar"), passwordHasher.hash(PASSWORD),
                Role.AUXILIAR, ClinicMailboxFixture.CLINIC_ID, clock.instant()));
    }

    private User dentist() {
        return users.save(User.createVerified(
                "Odontólogo de prueba", uniqueEmail("odontologo"), passwordHasher.hash(PASSWORD),
                Role.ODONTOLOGO, ClinicMailboxFixture.CLINIC_ID, clock.instant()));
    }

    private User platform() {
        return users.save(User.create(
                "Administrador de plataforma", uniqueEmail("plataforma"),
                passwordHasher.hash(PASSWORD), Role.PLATAFORMA));
    }

    private String loginToken(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private void forgot(String email) throws Exception {
        mockMvc.perform(post("/api/v1/auth/password/forgot")
                        .header("X-Clinic-Slug", CLINIC_SLUG)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s"}
                                """.formatted(email)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(FORGOT_MESSAGE));
    }

    private String resetToken(String email) {
        return transport.latestTokenTo(email).orElseThrow();
    }

    private void reset(String token, String newPassword) throws Exception {
        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"%s"}
                                """.formatted(token, newPassword)))
                .andExpect(status().isNoContent());
    }

    private void loginFails(String email, String password) throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isUnauthorized());
    }

    private int storedWithHash(String hash) {
        Integer total = db.queryForObject(
                "SELECT count(*) FROM tokens_restablecimiento_password WHERE hash_token = ?",
                Integer.class, hash);
        return total == null ? 0 : total;
    }

    @Test
    @DisplayName("CP-RF15-13: email reset revokes both existing sessions")
    void emailResetRevokesBothSessions() throws Exception {
        withMailbox();
        User user = auxiliar();
        String first = loginToken(user.email(), PASSWORD);
        String second = loginToken(user.email(), PASSWORD);
        assertThat(first).isNotEqualTo(second);
        agenda(first).andExpect(status().isOk());
        agenda(second).andExpect(status().isOk());
        forgot(user.email());

        reset(resetToken(user.email()), NEW_PASSWORD);

        agenda(first).andExpectAll(status().isUnauthorized(),
                result -> agenda(second).andExpect(status().isUnauthorized()));
        agenda(loginToken(user.email(), NEW_PASSWORD)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CP-RF15-13: temporary password revokes existing sessions")
    void temporaryPasswordRevokesExistingSessions() throws Exception {
        User user = auxiliar();
        String old = loginToken(user.email(), PASSWORD);
        String admin = loginToken(platform().email(), PASSWORD);
        agenda(old).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/platform/clinics/" + ClinicMailboxFixture.CLINIC_ID
                                + "/staff/" + user.id() + "/password/reset")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk());

        agenda(old).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CP-RF15-13: own password change keeps only the replacement token")
    void ownChangeKeepsOnlyReplacementToken() throws Exception {
        User user = auxiliar();
        String current = loginToken(user.email(), PASSWORD);
        String other = loginToken(user.email(), PASSWORD);
        agenda(other).andExpect(status().isOk());

        var response = change(current, PASSWORD);
        response.andExpectAll(status().isOk(), jsonPath("$.token").isNotEmpty(),
                result -> agenda(other).andExpect(status().isUnauthorized()),
                result -> agenda(current).andExpect(status().isUnauthorized()));
        String replacement = JsonPath.read(response.andReturn().getResponse().getContentAsString(), "$.token");
        agenda(replacement).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CP-RF15-13: platform password change revokes the old platform token")
    void platformChangeRevokesOldToken() throws Exception {
        User user = platform();
        String old = loginToken(user.email(), PASSWORD);
        var response = change(old, PASSWORD).andExpect(status().isOk());
        String replacement = JsonPath.read(response.andReturn().getResponse().getContentAsString(), "$.token");
        mockMvc.perform(get("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + old))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/platform/clinics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + replacement))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("CP-RF15-13: rejects a revoked bearer before checking its role")
    void revokedBearerIsRejectedBeforeRoleCheck() throws Exception {
        User user = auxiliar();
        String old = loginToken(user.email(), PASSWORD);
        var restricted = get("/api/v1/platform/clinics").header(HttpHeaders.AUTHORIZATION, "Bearer " + old);
        mockMvc.perform(restricted).andExpect(status().isForbidden());
        change(old, PASSWORD).andExpect(status().isOk());

        mockMvc.perform(restricted).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private ResultActions agenda(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/appointments")
                .param("date", java.time.LocalDate.now(clock).toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions change(String token, String currentPassword)
            throws Exception {
        return mockMvc.perform(put("/api/v1/auth/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"%s"}
                        """.formatted(currentPassword, NEW_PASSWORD)));
    }

    @Test
    @DisplayName("CP-RF15-01: solicitar el enlace con un correo registrado")
    void requestTheLinkOfARegisteredAddress() throws Exception {
        withMailbox();
        User auxiliar = auxiliar();

        forgot(auxiliar.email());

        assertThat(transport.count()).isEqualTo(1);
        MimeMessage message = transport.latestTo(auxiliar.email()).orElseThrow();
        assertThat(message.getSubject()).isEqualTo("Restablece tu contraseña");
        assertThat(CapturingJavaMailSenderFactory.body(message))
                .contains("/restablecer-contrasena?token=")
                .contains("1 hora");

        String rawToken = resetToken(auxiliar.email());
        assertThat(storedWithHash(rawToken)).as("the token itself is never stored").isZero();
        assertThat(storedWithHash(secrets.hash(rawToken))).isEqualTo(1);
        Integer window = db.queryForObject("""
                SELECT count(*) FROM tokens_restablecimiento_password
                 WHERE hash_token = ?
                   AND expira_en > now() + interval '59 minutes'
                   AND expira_en < now() + interval '61 minutes'
                """, Integer.class, secrets.hash(rawToken));
        assertThat(window).as("the link expires after one hour").isEqualTo(1);
    }

    @Test
    @DisplayName("CP-RF15-02: no revelar si un correo existe")
    void doesNotRevealWhetherAnAddressExists() throws Exception {
        withMailbox();
        long clinicB = TenantTestSupport.createClinic(db, "clinica-b", "Clínica B", true);
        String otherClinicEmail = uniqueEmail("ajena");
        TenantTestSupport.createUser(
                db, clinicB, "Auxiliar B", otherClinicEmail, passwordHasher.hash(PASSWORD),
                Role.AUXILIAR.name());
        String unknownEmail = uniqueEmail("inexistente");

        forgot(otherClinicEmail);
        forgot(unknownEmail);

        assertThat(transport.count()).isZero();
    }

    @Test
    @DisplayName("CP-RF15-03: restablecer con un enlace válido")
    void resetWithAValidLink() throws Exception {
        withMailbox();
        User auxiliar = auxiliar();
        forgot(auxiliar.email());
        String rawToken = resetToken(auxiliar.email());

        reset(rawToken, NEW_PASSWORD);

        loginToken(auxiliar.email(), NEW_PASSWORD);
        loginFails(auxiliar.email(), PASSWORD);

        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"%s"}
                                """.formatted(rawToken, "otra-clave-2026")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"))
                .andExpect(jsonPath("$.detail").value(INVALID_TOKEN_MESSAGE));
    }

    @Test
    @DisplayName("CP-RF15-05: un enlace nuevo anula el anterior")
    void aNewLinkInvalidatesThePreviousOne() throws Exception {
        withMailbox();
        User auxiliar = auxiliar();
        forgot(auxiliar.email());
        String first = resetToken(auxiliar.email());
        forgot(auxiliar.email());
        String second = resetToken(auxiliar.email());
        assertThat(second).isNotEqualTo(first);

        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"%s"}
                                """.formatted(first, NEW_PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));

        reset(second, NEW_PASSWORD);
        loginToken(auxiliar.email(), NEW_PASSWORD);
    }

    @Test
    @DisplayName("CP-RF15-06: exigir la política de contraseña")
    void enforcesThePasswordPolicy() throws Exception {
        withMailbox();
        User auxiliar = auxiliar();
        forgot(auxiliar.email());
        String rawToken = resetToken(auxiliar.email());

        mockMvc.perform(post("/api/v1/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"corta"}
                                """.formatted(rawToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"))
                .andExpect(jsonPath("$.detail").value(POLICY_MESSAGE));

        Timestamp usedAt = db.queryForObject(
                "SELECT usado_en FROM tokens_restablecimiento_password WHERE hash_token = ?",
                Timestamp.class, secrets.hash(rawToken));
        assertThat(usedAt).as("the token is not consumed by a rejected password").isNull();

        reset(rawToken, NEW_PASSWORD);
    }

    @Test
    @DisplayName("CP-RF15-07: cambiar la contraseña con la sesión abierta")
    void changeThePasswordWithTheSessionOpen() throws Exception {
        User dentist = dentist();
        String token = loginToken(dentist.email(), PASSWORD);

        mockMvc.perform(put("/api/v1/auth/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"equivocada","newPassword":"%s"}
                                """.formatted(NEW_PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"))
                .andExpect(jsonPath("$.detail").value(WRONG_PASSWORD_MESSAGE));

        mockMvc.perform(put("/api/v1/auth/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"%s"}
                                """.formatted(PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        loginToken(dentist.email(), NEW_PASSWORD);
        loginFails(dentist.email(), PASSWORD);

        mockMvc.perform(put("/api/v1/auth/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"otra-clave-2026"}
                                """.formatted(NEW_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CP-RF15-08: el segundo factor se mantiene")
    void theSecondFactorSurvivesTheReset() throws Exception {
        User auxiliar = auxiliar();
        MfaTestClient.activate(mockMvc, auxiliar.email());
        withMailbox();
        forgot(auxiliar.email());

        reset(resetToken(auxiliar.email()), NEW_PASSWORD);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(auxiliar.email(), NEW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(true))
                .andExpect(jsonPath("$.challenge").isNotEmpty())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("CP-RF15-09: contraseña temporal desde la plataforma")
    void thePlatformHandsOutATemporaryPassword() throws Exception {
        User auxiliar = auxiliar();
        User dentist = dentist();
        User admin = platform();
        String platformToken = loginToken(admin.email(), PASSWORD);

        long clinicB = TenantTestSupport.createClinic(db, "roster-b", "Clínica B", true);
        TenantTestSupport.createUser(db, clinicB, "Auxiliar B", uniqueEmail("roster-b"),
                passwordHasher.hash(PASSWORD), "AUXILIAR");
        String roster = "/api/v1/platform/clinics/" + ClinicMailboxFixture.CLINIC_ID + "/staff";
        String assistantToken = loginToken(auxiliar.email(), PASSWORD);
        String dentistToken = loginToken(dentist.email(), PASSWORD);
        String rosterBody = mockMvc.perform(get(roster)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> rows = JsonPath.read(rosterBody, "$");
        assertThat(rows).allSatisfy(row -> assertThat(row.keySet())
                .containsExactlyInAnyOrder("id", "name", "email", "role", "active"));
        assertThat(rows).noneMatch(row -> "Auxiliar B".equals(row.get("name")));
        for (User member : List.of(auxiliar, dentist)) {
            assertThat(rows).anySatisfy(row -> {
                assertThat(((Number) row.get("id")).longValue()).isEqualTo(member.id());
                assertThat(row.get("email")).isEqualTo(member.email());
                assertThat(row.get("name")).isEqualTo(member.name());
                assertThat(row.get("role")).isEqualTo(member.role().name());
                assertThat(row.get("active")).isEqualTo(member.isActive());
            });
        }
        for (String token : List.of(assistantToken, dentistToken)) {
            mockMvc.perform(get(roster).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get(roster)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/platform/clinics/" + Long.MAX_VALUE + "/staff")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken))
                .andExpect(status().isNotFound());

        String body = mockMvc.perform(post("/api/v1/platform/clinics/"
                                + ClinicMailboxFixture.CLINIC_ID + "/staff/" + auxiliar.id()
                                + "/password/reset")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String temporary = JsonPath.read(body, "$.temporaryPassword");

        assertThat(db.queryForObject(
                "SELECT password_hash FROM usuarios WHERE id_usuario = ?",
                String.class, auxiliar.id())).isNotEqualTo(temporary);

        mockMvc.perform(post("/api/v1/platform/clinics/" + ClinicMailboxFixture.CLINIC_ID
                                + "/staff/" + auxiliar.id() + "/password/reset")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + loginToken(auxiliar.email(), temporary)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/platform/clinics/" + ClinicMailboxFixture.CLINIC_ID
                                + "/staff/" + auxiliar.id() + "/password/reset")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + dentistToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/platform/clinics/" + ClinicMailboxFixture.CLINIC_ID
                                + "/staff/" + auxiliar.id() + "/password/reset"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CP-RF15-10: obligar a cambiar la contraseña temporal")
    void forcesTheChangeOfTheTemporaryPassword() throws Exception {
        User auxiliar = auxiliar();
        String platformToken = loginToken(platform().email(), PASSWORD);
        String body = mockMvc.perform(post("/api/v1/platform/clinics/"
                                + ClinicMailboxFixture.CLINIC_ID + "/staff/" + auxiliar.id()
                                + "/password/reset")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + platformToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String temporary = JsonPath.read(body, "$.temporaryPassword");

        String token = loginToken(auxiliar.email(), temporary);

        mockMvc.perform(get("/api/v1/appointments")
                        .param("date", java.time.LocalDate.now().toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"))
                .andExpect(jsonPath("$.detail").value(CHANGE_REQUIRED_MESSAGE));

        var changed = change(token, temporary).andExpect(status().isOk());
        String replacement = JsonPath.read(changed.andReturn().getResponse().getContentAsString(), "$.token");
        agenda(token).andExpect(status().isUnauthorized());
        agenda(replacement).andExpect(status().isOk());
    }
}
