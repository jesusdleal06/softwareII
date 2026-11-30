package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * The frontend learns the platform domain from the API instead of hardcoding it, so
 * a deployment that changes {@code app.platform.domain} keeps the platform panel
 * reachable. The endpoint is public and read-only: it publishes the two hosts the
 * API itself treats as the platform ({@code TenantResolutionFilter#isPlatformHost})
 * and nothing else.
 *
 * <p>{@code app.platform.admin-domain} defaults to {@code admin.<platform domain>} in
 * {@code application.properties}; the context below overrides only the platform
 * domain, so a response that still names the shipped default means the derivation
 * broke.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.platform.domain=clinica.example.com"
})
@AutoConfigureMockMvc
class PublicPlatformIntegrationTest {

    private static final String ENDPOINT = "/api/v1/public/platform";
    private static final String CONFIGURED_DOMAIN = "clinica.example.com";
    private static final String CONFIGURED_ADMIN_DOMAIN = "admin.clinica.example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper json;

    @Test
    @DisplayName("GET /api/v1/public/platform returns the configured platform and admin domains")
    void returnsTheConfiguredPlatformDomains() throws Exception {
        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domain").value(CONFIGURED_DOMAIN))
                .andExpect(jsonPath("$.adminDomain").value(CONFIGURED_ADMIN_DOMAIN));
    }

    @Test
    @DisplayName("GET /api/v1/public/platform returns exactly the two hosts, with no clinic data")
    void returnsOnlyTheTwoHosts() throws Exception {
        String body = mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        Map<String, Object> payload = json.readValue(body, new TypeReference<Map<String, Object>>() {
        });

        assertThat(payload.keySet()).as("payload keys").containsExactlyInAnyOrder("domain", "adminDomain");
    }

    @Test
    @DisplayName("GET /api/v1/public/platform answers on the platform host, where the panel loads")
    void answersOnThePlatformHost() throws Exception {
        // The platform host has no clinic on purpose, so the tenant filter resolves no
        // tenant there. It must still let this endpoint through: the panel that needs
        // the domain runs exactly on this host.
        mockMvc.perform(get(ENDPOINT).header(HttpHeaders.HOST, CONFIGURED_ADMIN_DOMAIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domain").value(CONFIGURED_DOMAIN))
                .andExpect(jsonPath("$.adminDomain").value(CONFIGURED_ADMIN_DOMAIN));

        mockMvc.perform(get(ENDPOINT).header(HttpHeaders.HOST, CONFIGURED_DOMAIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domain").value(CONFIGURED_DOMAIN));
    }

    @Test
    @DisplayName("GET /api/v1/public/platform answers on a clinic host and needs no session")
    void answersOnAClinicHostWithoutASession() throws Exception {
        mockMvc.perform(get(ENDPOINT).header(HttpHeaders.HOST, "villadent.example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domain").value(CONFIGURED_DOMAIN));
    }
}
