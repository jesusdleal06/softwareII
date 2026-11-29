package co.edu.unipamplona.villadent.shared.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A clinic host in local development sends its own {@code Origin}, so the browser
 * preflights every POST; the CORS filter must answer with that origin instead of
 * {@code 403 Invalid CORS request}. The platform domain is the loopback development
 * domain here, which is what unlocks {@code http://{slug}.localhost}.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"app.bootstrap-admin.enabled=false", "app.platform.domain=localhost"})
@AutoConfigureMockMvc
class SecurityConfigCorsLocalhostIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CP-RF14-14: a clinic host preflight is answered instead of rejected")
    void clinicHostPreflightIsAllowed() throws Exception {
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://demo.localhost:4291")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://demo.localhost:4291"));
    }

    @Test
    @DisplayName("A loopback platform domain does not open http to a foreign host")
    void foreignHttpOriginIsStillRejected() throws Exception {
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://villadent.example.com:4291")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }
}
