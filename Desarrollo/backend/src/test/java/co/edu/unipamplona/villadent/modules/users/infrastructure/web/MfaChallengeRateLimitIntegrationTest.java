package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import co.edu.unipamplona.villadent.modules.users.MfaTestClient;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.support.ClinicOneTenantExtension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The brake of the second factor: the challenge endpoint has its own counter, per IP
 * and per minute, so guessing a six digit code inside the five minutes the challenge
 * lives is not free. The counter is the one of {@code shared/ratelimit}; this test only
 * proves the new family is wired to it.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.rate-limit.enabled=true",
        "app.rate-limit.mfa-challenge-per-minute=2",
        "app.verification.client-ip-header=" + MfaChallengeRateLimitIntegrationTest.CLIENT_IP_HEADER
})
@AutoConfigureMockMvc
@ExtendWith(ClinicOneTenantExtension.class)
class MfaChallengeRateLimitIntegrationTest {

    static final String CLIENT_IP_HEADER = "X-Forwarded-For";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwordHasher;

    private String challengeOfAnAuxiliar() throws Exception {
        User user = users.save(User.create(
                "Usuario con factor", MfaTestClient.uniqueEmail("limited"),
                passwordHasher.hash(MfaTestClient.PASSWORD), Role.AUXILIAR));
        MfaTestClient.activate(mockMvc, user.email());
        return MfaTestClient.challenge(mockMvc, user.email());
    }

    private MockHttpServletRequestBuilder attempt(String clientIp, String challenge) {
        return post("/api/v1/auth/login/mfa")
                .header(CLIENT_IP_HEADER, clientIp)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"challenge":"%s","code":"000000"}
                        """.formatted(challenge));
    }

    @Test
    @DisplayName("Superar el cupo de intentos del segundo factor responde 429 RATE_LIMITED")
    void theChallengeEndpointHasItsOwnQuota() throws Exception {
        String clientIp = "203.0.113.40";
        String challenge = challengeOfAnAuxiliar();

        mockMvc.perform(attempt(clientIp, challenge)).andExpect(status().isUnauthorized());
        mockMvc.perform(attempt(clientIp, challenge)).andExpect(status().isUnauthorized());

        MvcResult rejected = mockMvc.perform(attempt(clientIp, challenge))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.detail").value(
                        "Demasiadas solicitudes. Espera un momento e intenta de nuevo."))
                .andReturn();

        long retryAfter = Long.parseLong(rejected.getResponse().getHeader(HttpHeaders.RETRY_AFTER));
        assertThat(retryAfter).as("the rest of the one minute window").isBetween(1L, 60L);
    }

    @Test
    @DisplayName("El cupo del segundo factor no consume el del login con contraseña ni el de otra IP")
    void theQuotaIsPerClientAndPerFamily() throws Exception {
        String limitedIp = "203.0.113.41";
        String otherIp = "203.0.113.42";
        String challenge = challengeOfAnAuxiliar();
        mockMvc.perform(attempt(limitedIp, challenge)).andExpect(status().isUnauthorized());
        mockMvc.perform(attempt(limitedIp, challenge)).andExpect(status().isUnauthorized());
        mockMvc.perform(attempt(limitedIp, challenge)).andExpect(status().isTooManyRequests());

        mockMvc.perform(attempt(otherIp, challenge)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/login")
                        .header(CLIENT_IP_HEADER, limitedIp)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nadie@villadent.co","password":"clave-segura"}
                                """))
                .andExpect(status().isUnauthorized());
    }
}
