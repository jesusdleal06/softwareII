package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.MockMvc;

/**
 * With {@code app.tenancy.default-slug} empty the proxy fallback is disabled, so
 * an unknown Host without {@code X-Clinic-Slug} is a 404 instead of clinic 1.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.tenancy.default-slug="
})
@AutoConfigureMockMvc
class TenantDefaultSlugDisabledIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CP-RF14-02: with the default slug disabled an unknown Host is 404")
    void anUnknownHostWithoutASlugIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/public/clinic").header(HttpHeaders.HOST, "api:8080"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("clinic_not_found"));
    }

    @Test
    @DisplayName("CP-RF14-02: the slug header keeps working with the default disabled")
    void anExplicitSlugStillResolves() throws Exception {
        mockMvc.perform(get("/api/v1/public/clinic").header("X-Clinic-Slug", "villadent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("villadent"));
    }
}
