package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.MfaTestClient;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import java.util.List;
import java.util.Map;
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
 * Configuring, activating and removing the own second factor, checked against the
 * database: the secret must be stored encrypted, the factor only becomes active with a
 * proven code and removing it returns the account to the login of a single step.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class MfaEnrollmentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User createUser(Role role) {
        return users.save(User.create(
                "Usuario con factor", MfaTestClient.uniqueEmail(role.name().toLowerCase()),
                passwordHasher.hash(MfaTestClient.PASSWORD), role));
    }

    private Map<String, Object> storedFactor(User user) {
        return jdbcTemplate.queryForMap("""
                SELECT totp_secret_cifrado, totp_activado_en, totp_ultimo_paso
                  FROM usuarios WHERE id_usuario = ?
                """, user.id());
    }

    @Test
    @DisplayName("Enroll entrega el secreto, la URL del QR y diez códigos, y no activa el factor")
    void enrollConfiguresWithoutActivating() throws Exception {
        User user = createUser(Role.AUXILIAR);

        MfaTestClient.Enrollment enrollment =
                MfaTestClient.enroll(mockMvc, MfaTestClient.sessionToken(mockMvc, user.email()));

        assertThat(enrollment.recoveryCodes()).hasSize(10).doesNotHaveDuplicates();
        assertThat(enrollment.otpauthUrl())
                .startsWith("otpauth://totp/")
                .contains("AgendaPro")
                .contains("secret=" + enrollment.secret())
                .contains("issuer=AgendaPro");
        assertThat(enrollment.secret()).matches("[A-Z2-7]+");

        Map<String, Object> stored = storedFactor(user);
        assertThat(stored.get("totp_activado_en"))
                .as("configuring is not activating")
                .isNull();
        assertThat(stored.get("totp_ultimo_paso")).isNull();

        // The login still hands out a token: the factor is not active yet.
        MfaTestClient.sessionToken(mockMvc, user.email());
    }

    @Test
    @DisplayName("El secreto queda cifrado en la base: la columna no contiene el secreto en claro")
    void theSecretIsStoredEncrypted() throws Exception {
        User user = createUser(Role.AUXILIAR);

        MfaTestClient.Enrollment enrollment =
                MfaTestClient.enroll(mockMvc, MfaTestClient.sessionToken(mockMvc, user.email()));

        byte[] stored = jdbcTemplate.queryForObject(
                "SELECT totp_secret_cifrado FROM usuarios WHERE id_usuario = ?", byte[].class, user.id());

        assertThat(stored).isNotEmpty();
        assertThat(stored).isNotEqualTo(enrollment.secret().getBytes(UTF_8));
        assertThat(new String(stored, UTF_8))
                .as("the ciphertext never carries the secret in clear text")
                .doesNotContain(enrollment.secret());
    }

    @Test
    @DisplayName("Activate con un código equivocado responde 400 y no activa nada")
    void activateWithAWrongCodeChangesNothing() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.enroll(mockMvc, MfaTestClient.sessionToken(mockMvc, user.email()));

        mockMvc.perform(post("/api/v1/auth/mfa/activate")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + MfaTestClient.sessionToken(mockMvc, user.email()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"000000"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CODE"))
                .andExpect(jsonPath("$.detail").value("El código no es válido o ya venció."));

        assertThat(storedFactor(user).get("totp_activado_en")).isNull();
        MfaTestClient.sessionToken(mockMvc, user.email());
    }

    @Test
    @DisplayName("Activar sin haber configurado el factor responde 409 MFA_NOT_ENROLLED")
    void activateWithoutEnrollmentIsAConflict() throws Exception {
        User user = createUser(Role.AUXILIAR);

        mockMvc.perform(post("/api/v1/auth/mfa/activate")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + MfaTestClient.sessionToken(mockMvc, user.email()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"123456"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MFA_NOT_ENROLLED"));
    }

    @Test
    @DisplayName("Activate con el código correcto activa el factor y desde entonces el login lo pide")
    void activateWithTheRightCodeTurnsTheFactorOn() throws Exception {
        User user = createUser(Role.AUXILIAR);

        MfaTestClient.activate(mockMvc, user.email());

        assertThat(storedFactor(user).get("totp_activado_en")).isNotNull();
        MfaTestClient.challenge(mockMvc, user.email());
    }

    @Test
    @DisplayName("Configurar otra vez un factor ya activo responde 409 MFA_ALREADY_ACTIVE")
    void enrollingAgainIsAConflict() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());
        String sessionToken = sessionAfterSecondStep(user, enrollment);

        mockMvc.perform(post("/api/v1/auth/mfa/enroll")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessionToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MFA_ALREADY_ACTIVE"));
    }

    @Test
    @DisplayName("Los endpoints del factor exigen sesión")
    void enrollmentNeedsASession() throws Exception {
        mockMvc.perform(post("/api/v1/auth/mfa/enroll"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("DELETE /auth/mfa con un código válido devuelve el login de un solo paso")
    void deactivateWithAValidCodeRemovesTheFactor() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());
        String sessionToken = sessionAfterSecondStep(user, enrollment);

        mockMvc.perform(delete("/api/v1/auth/mfa")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s"}
                                """.formatted(MfaTestClient.currentCode(enrollment.secret()))))
                .andExpect(status().isNoContent());

        Map<String, Object> stored = storedFactor(user);
        assertThat(stored.get("totp_secret_cifrado")).isNull();
        assertThat(stored.get("totp_activado_en")).isNull();
        assertThat(stored.get("totp_ultimo_paso")).isNull();
        MfaTestClient.sessionToken(mockMvc, user.email());
    }

    @Test
    @DisplayName("DELETE /auth/mfa también acepta un código de recuperación")
    void deactivateAcceptsARecoveryCode() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());
        String sessionToken = sessionAfterSecondStep(user, enrollment);

        mockMvc.perform(delete("/api/v1/auth/mfa")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s"}
                                """.formatted(enrollment.recoveryCodes().get(3))))
                .andExpect(status().isNoContent());

        MfaTestClient.sessionToken(mockMvc, user.email());
    }

    @Test
    @DisplayName("DELETE /auth/mfa con un código equivocado responde 400 y conserva el factor")
    void deactivateWithAWrongCodeKeepsTheFactor() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());
        String sessionToken = sessionAfterSecondStep(user, enrollment);

        mockMvc.perform(delete("/api/v1/auth/mfa")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessionToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"000000"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CODE"));

        assertThat(storedFactor(user).get("totp_activado_en")).isNotNull();
    }

    @Test
    @DisplayName("Los códigos de recuperación quedan como hash: ni el texto ni el código son legibles")
    void recoveryCodesAreStoredAsHashes() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());

        List<String> stored = jdbcTemplate.queryForList(
                "SELECT hash_codigo FROM codigos_recuperacion_mfa WHERE id_usuario = ?",
                String.class, user.id());

        assertThat(stored).hasSize(10);
        assertThat(stored).allSatisfy(hash -> assertThat(hash).matches("[0-9a-f]{64}"));
        for (String code : enrollment.recoveryCodes()) {
            String normalized = code.replace("-", "");
            assertThat(stored)
                    .as("the code itself is never stored")
                    .noneMatch(hash -> hash.contains(normalized));
        }
    }

    /** The factor is active, so a session only comes from the second step. */
    private String sessionAfterSecondStep(User user, MfaTestClient.Enrollment enrollment) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login/mfa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challenge":"%s","code":"%s"}
                                """.formatted(MfaTestClient.challenge(mockMvc, user.email()),
                                MfaTestClient.currentCode(enrollment.secret()))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.token");
    }
}
