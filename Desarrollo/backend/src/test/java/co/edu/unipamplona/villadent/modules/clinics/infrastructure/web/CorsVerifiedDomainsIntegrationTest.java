package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
class CorsVerifiedDomainsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate db;

    @Test
    @DisplayName("a verified domain registered after startup is allowed without restarting")
    void verifiedDomainRegisteredAfterStartupIsAllowed() throws Exception {
        String slug = "cors-" + UUID.randomUUID().toString().substring(0, 8);
        db.update("""
                insert into clinicas (slug, nombre, nombre_corto, activa)
                values (?, ?, ?, true)
                on conflict (slug) do update set activa = true
                """, slug, "Clínica CORS", "CORS");
        Long clinicId = db.queryForObject(
                "select id_clinica from clinicas where slug = ?", Long.class, slug);
        String domain = slug + ".example.com";
        db.update("""
                insert into dominios_clinica (dominio, id_clinica, verificado)
                values (?, ?, true)
                on conflict ((lower(dominio))) where liberado_en is null do update
                    set id_clinica = excluded.id_clinica, verificado = true
                """, domain, clinicId);

        mockMvc.perform(options("/api/v1/public/clinic")
                        .header(HttpHeaders.ORIGIN, "https://" + domain)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://" + domain));
    }
}
