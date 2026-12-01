package co.edu.unipamplona.villadent.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * With the brake off nothing is rejected, even with a quota of one request: the
 * switch is what keeps a suite, or a development session, from exhausting a window.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.rate-limit.enabled=false",
        "app.rate-limit.appointments-per-hour=1",
        "app.rate-limit.availability-per-hour=1"
})
@AutoConfigureMockMvc
class PublicEndpointRateLimitDisabledIntegrationTest {

    private static final String AVAILABILITY =
            "/api/v1/public/availability?dentistId=1&date=2030-01-02&procedureId=1";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("con app.rate-limit.enabled=false no se rechaza ninguna solicitud")
    void nothingIsRejectedWhenTheLimitIsOff() throws Exception {
        for (int request = 1; request <= 5; request++) {
            MvcResult booking = mockMvc.perform(post("/api/v1/public/appointments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andReturn();
            assertThat(booking.getResponse().getStatus())
                    .as("booking request %d reaches the controller instead of the brake", request)
                    .isEqualTo(HttpStatus.BAD_REQUEST.value());

            MvcResult availability = mockMvc.perform(get(AVAILABILITY)).andReturn();
            assertThat(availability.getResponse().getStatus())
                    .as("availability request %d is never rate limited", request)
                    .isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        }
    }
}
