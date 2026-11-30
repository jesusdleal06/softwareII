package co.edu.unipamplona.villadent.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The brake on the two public entry points, with tiny quotas so a test never needs
 * an hour. The proxy header is the configurable client IP header, so every test
 * drives its own IP and starts with a fresh counter.
 *
 * <p>An invalid booking body answers {@code 400} long before any business rule runs,
 * which keeps the test independent of dentists, procedures and the phone
 * verification: the brake counts every request, valid or not.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.rate-limit.enabled=true",
        "app.rate-limit.appointments-per-hour=2",
        "app.rate-limit.availability-per-hour=2",
        "app.verification.client-ip-header=" + PublicEndpointRateLimitIntegrationTest.CLIENT_IP_HEADER
})
@AutoConfigureMockMvc
class PublicEndpointRateLimitIntegrationTest {

    static final String CLIENT_IP_HEADER = "X-Forwarded-For";

    private static final String APPOINTMENTS = "/api/v1/public/appointments";
    private static final String AVAILABILITY =
            "/api/v1/public/availability?dentistId=1&date=2030-01-02&procedureId=1";

    @Autowired
    private MockMvc mockMvc;

    private MockHttpServletRequestBuilder book(String clientIp) {
        return post(APPOINTMENTS)
                .header(CLIENT_IP_HEADER, clientIp)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
    }

    private MockHttpServletRequestBuilder availability(String clientIp) {
        return get(AVAILABILITY).header(CLIENT_IP_HEADER, clientIp);
    }

    @Test
    @DisplayName("superar el cupo de citas responde 429 con el ProblemDetail de la API y Retry-After")
    void publicBookingIsRejectedAfterItsQuota() throws Exception {
        String clientIp = "203.0.113.10";
        mockMvc.perform(book(clientIp)).andExpect(status().isBadRequest());
        mockMvc.perform(book(clientIp)).andExpect(status().isBadRequest());

        MvcResult rejected = mockMvc.perform(book(clientIp))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.title").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.status").value(HttpStatus.TOO_MANY_REQUESTS.value()))
                .andExpect(jsonPath("$.detail").value(
                        "Demasiadas solicitudes. Espera un momento e intenta de nuevo."))
                .andReturn();

        long retryAfter = Long.parseLong(rejected.getResponse().getHeader(HttpHeaders.RETRY_AFTER));
        assertThat(retryAfter)
                .as("the seconds left of the one hour window of the oldest counted request")
                .isBetween(3599L, 3600L);

        mockMvc.perform(get("/api/v1/public/clinic").header(CLIENT_IP_HEADER, clientIp))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("un rechazo no toca el resto de rutas públicas de la misma IP")
    void otherPublicEndpointsKeepAnsweringFromTheSameIp() throws Exception {
        String clientIp = "203.0.113.11";
        mockMvc.perform(book(clientIp)).andExpect(status().isBadRequest());
        mockMvc.perform(book(clientIp)).andExpect(status().isBadRequest());
        mockMvc.perform(book(clientIp)).andExpect(status().isTooManyRequests());

        mockMvc.perform(get("/api/v1/public/dentists").header(CLIENT_IP_HEADER, clientIp))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/public/procedures").header(CLIENT_IP_HEADER, clientIp))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("la disponibilidad tiene su propio contador, independiente del de las citas")
    void availabilityHasItsOwnCounter() throws Exception {
        String clientIp = "203.0.113.12";
        assertThat(mockMvc.perform(availability(clientIp)).andReturn().getResponse().getStatus())
                .isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(mockMvc.perform(availability(clientIp)).andReturn().getResponse().getStatus())
                .isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        mockMvc.perform(availability(clientIp)).andExpect(status().isTooManyRequests());

        mockMvc.perform(book(clientIp)).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("otra IP no consume el cupo de la primera")
    void anotherIpDoesNotConsumeTheFirstIpsQuota() throws Exception {
        String firstIp = "203.0.113.13";
        mockMvc.perform(book(firstIp)).andExpect(status().isBadRequest());
        mockMvc.perform(book(firstIp)).andExpect(status().isBadRequest());
        mockMvc.perform(book(firstIp)).andExpect(status().isTooManyRequests());

        mockMvc.perform(book("198.51.100.14")).andExpect(status().isBadRequest());
    }
}
