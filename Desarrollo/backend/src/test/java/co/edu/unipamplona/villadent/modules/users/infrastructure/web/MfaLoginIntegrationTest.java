package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The two step login: with an active factor the password alone issues no session, and
 * the session only arrives when the code (of the app or a recovery code) is right.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class MfaLoginIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    @Autowired
    private JwtEncoder jwtEncoder;

    private User createUser(Role role) {
        return users.save(User.create(
                "Usuario con factor", MfaTestClient.uniqueEmail(role.name().toLowerCase()),
                passwordHasher.hash(MfaTestClient.PASSWORD), role));
    }

    private org.springframework.test.web.servlet.ResultActions submitCode(String challenge, String code)
            throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login/mfa")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"challenge":"%s","code":"%s"}
                        """.formatted(challenge, code)));
    }

    @Test
    @DisplayName("Con el factor activo el login devuelve el desafío, sin token de sesión")
    void anActiveFactorStopsTheLoginAtTheChallenge() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.activate(mockMvc, user.email());

        String challenge = MfaTestClient.challenge(mockMvc, user.email());

        mockMvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + challenge))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("El código correcto del autenticador entrega un JWT de sesión válido")
    void theRightCodeIssuesASessionToken() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());
        String challenge = MfaTestClient.challenge(mockMvc, user.email());

        String body = submitCode(challenge, MfaTestClient.currentCode(enrollment.secret()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.mfaRequired").value(false))
                .andExpect(jsonPath("$.user.email").value(user.email()))
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(body, "$.token");
        mockMvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un código equivocado responde 401 INVALID_MFA_CODE y no abre sesión")
    void aWrongCodeAnswersUnauthorized() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.activate(mockMvc, user.email());
        String challenge = MfaTestClient.challenge(mockMvc, user.email());

        String wrongCode = MfaTestClient.currentCode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ").equals("000000")
                ? "111111" : "000000";
        submitCode(challenge, wrongCode)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CODE"))
                .andExpect(jsonPath("$.detail").value("El código no es válido o ya venció."));
    }

    @Test
    @DisplayName("Un código ya usado no se acepta dos veces, aunque siga en la ventana")
    void aReplayedCodeIsRefused() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());
        String code = MfaTestClient.currentCode(enrollment.secret());

        submitCode(MfaTestClient.challenge(mockMvc, user.email()), code).andExpect(status().isOk());

        submitCode(MfaTestClient.challenge(mockMvc, user.email()), code)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CODE"));
    }

    @Test
    @DisplayName("Un código de recuperación entrega sesión una sola vez")
    void aRecoveryCodeOpensOneSessionOnly() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());
        String recoveryCode = enrollment.recoveryCodes().get(0);

        submitCode(MfaTestClient.challenge(mockMvc, user.email()), recoveryCode)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        submitCode(MfaTestClient.challenge(mockMvc, user.email()), recoveryCode)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CODE"));
    }

    @Test
    @DisplayName("Un desafío vencido responde 401 INVALID_MFA_CHALLENGE")
    void anExpiredChallengeIsRefused() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.activate(mockMvc, user.email());

        // The challenge is checked before the code, so any code proves the point: the
        // expired challenge never reaches the second factor.
        submitCode(expiredChallengeOf(user), "123456")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CHALLENGE"));
    }

    @Test
    @DisplayName("Un desafío manipulado, ausente o que no es un desafío responde 401 INVALID_MFA_CHALLENGE")
    void tamperedAndForeignChallengesAreRefused() throws Exception {
        User user = createUser(Role.AUXILIAR);
        MfaTestClient.Enrollment enrollment = MfaTestClient.activate(mockMvc, user.email());
        String code = MfaTestClient.currentCode(enrollment.secret());
        String sessionToken = MfaTestClient.sessionToken(mockMvc, otherUser().email());

        submitCode(MfaTestClient.challenge(mockMvc, user.email()) + "0", code)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CHALLENGE"));
        submitCode("", code)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        submitCode(sessionToken, code)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_MFA_CHALLENGE"));
    }

    private User otherUser() {
        return users.save(User.create(
                "Otro usuario", MfaTestClient.uniqueEmail("other"),
                passwordHasher.hash(MfaTestClient.PASSWORD), Role.ODONTOLOGO));
    }

    private String expiredChallengeOf(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("agendapro")
                .subject(user.email())
                .issuedAt(now.minus(Duration.ofMinutes(20)))
                .expiresAt(now.minus(Duration.ofMinutes(15)))
                .claim("mfa", "challenge")
                .claim("userId", user.id())
                .claim("clinicId", user.clinicId())
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
