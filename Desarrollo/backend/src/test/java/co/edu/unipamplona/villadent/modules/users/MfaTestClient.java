package co.edu.unipamplona.villadent.modules.users;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.shared.mfa.Base32;
import co.edu.unipamplona.villadent.shared.mfa.Totp;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Drives the two steps of the login and the enrollment of the second factor over HTTP,
 * so every test exercises the contract the staff screen consumes and none of them
 * reaches into the internals of the module.
 */
public final class MfaTestClient {

    public static final String PASSWORD = "clave-segura";

    public record Enrollment(String secret, String otpauthUrl, List<String> recoveryCodes) {
    }

    private MfaTestClient() {
    }

    public static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@villadent.co";
    }

    public static ResultActions login(MockMvc mvc, String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, PASSWORD)));
    }

    /** The session token of an account that has no active factor. */
    public static String sessionToken(MockMvc mvc, String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(false))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    /** The challenge of an account whose login stopped at the second step. */
    public static String challenge(MockMvc mvc, String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(true))
                .andExpect(jsonPath("$.challenge").isNotEmpty())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.user").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.challenge");
    }

    public static Enrollment enroll(MockMvc mvc, String sessionToken) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/mfa/enroll")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessionToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secret").isNotEmpty())
                .andExpect(jsonPath("$.otpauthUrl").isNotEmpty())
                .andExpect(jsonPath("$.recoveryCodes.length()").value(10))
                .andReturn().getResponse().getContentAsString();
        return new Enrollment(
                JsonPath.read(body, "$.secret"),
                JsonPath.read(body, "$.otpauthUrl"),
                JsonPath.read(body, "$.recoveryCodes"));
    }

    /** The code the authenticator app shows right now for that secret. */
    public static String currentCode(String secret) {
        return Totp.codeAt(Base32.decode(secret), Totp.stepAt(Instant.now(), Totp.DEFAULT_STEP_SECONDS),
                Totp.DEFAULT_DIGITS);
    }

    /** Enrolls and activates the factor of an account whose password is {@link #PASSWORD}. */
    public static Enrollment activate(MockMvc mvc, String email) throws Exception {
        Enrollment enrollment = enroll(mvc, sessionToken(mvc, email));
        mvc.perform(post("/api/v1/auth/mfa/activate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessionToken(mvc, email))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s"}
                                """.formatted(currentCode(enrollment.secret()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        return enrollment;
    }
}
