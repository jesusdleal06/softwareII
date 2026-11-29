package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Without {@code app.whatsapp.app-secret} no signature can be verified, so every
 * event must be rejected and logged: accepting them would let anyone forge an
 * event in the name of Meta.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.bootstrap-admin.enabled=false",
        "app.reminders.scheduler.enabled=false",
        "app.whatsapp.app-secret=",
        "app.whatsapp.webhook-verify-token=token-de-verificacion"
})
@AutoConfigureMockMvc
class WhatsAppWebhookUnconfiguredSecretIntegrationTest {

    private static final String WEBHOOK = "/api/v1/public/whatsapp/webhook";
    private static final String SIGNATURE_HEADER = "X-Hub-Signature-256";
    private static final List<String> TABLES = List.of(
            "credenciales_whatsapp",
            "citas",
            "recordatorios",
            "pacientes",
            "codigos_verificacion",
            "tokens_verificacion",
            "reportes_generados");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Sin app secret configurado, un webhook firmado se rechaza y no cambia nada")
    void aSignedWebhookIsRejectedWhenTheSecretIsMissing() throws Exception {
        String body = payloadWithPhoneNumberId(uniquePhoneNumberId());
        Map<String, Long> before = tableCounts();

        mockMvc.perform(post(WEBHOOK)
                        // A well formed header, of the shape a forged event would carry.
                        .header(SIGNATURE_HEADER, "sha256=" + "0".repeat(64))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.getBytes(UTF_8)))
                .andExpect(status().isInternalServerError());

        assertThat(tableCounts()).isEqualTo(before);
    }

    @Test
    @DisplayName("Sin app secret configurado, un webhook sin firma también se rechaza")
    void anUnsignedWebhookIsRejectedWhenTheSecretIsMissing() throws Exception {
        String body = payloadWithPhoneNumberId(uniquePhoneNumberId());
        Map<String, Long> before = tableCounts();

        mockMvc.perform(post(WEBHOOK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.getBytes(UTF_8)))
                .andExpect(status().isInternalServerError());

        assertThat(tableCounts()).isEqualTo(before);
    }

    private Map<String, Long> tableCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String table : TABLES) {
            counts.put(table, jdbcTemplate.queryForObject("select count(*) from " + table, Long.class));
        }
        return counts;
    }

    private static String uniquePhoneNumberId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private static String payloadWithPhoneNumberId(String phoneNumberId) {
        return """
                {"object":"whatsapp_business_account","entry":[{"id":"1234567890","changes":[{"field":"messages",\
                "value":{"messaging_product":"whatsapp",\
                "metadata":{"display_phone_number":"573001112233","phone_number_id":"%s"},\
                "messages":[]}}]}]}""".formatted(phoneNumberId);
    }

}
