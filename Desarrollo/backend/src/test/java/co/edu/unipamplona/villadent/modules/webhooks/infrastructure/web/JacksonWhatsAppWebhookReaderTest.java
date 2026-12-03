package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppDeliveryStatus;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class JacksonWhatsAppWebhookReaderTest {

    @Test
    @DisplayName("CP-RF05-10: reads all statuses with the phone number id of their own change")
    void parsesBatchedStatuses() {
        var reader = new JacksonWhatsAppWebhookReader(JsonMapper.builder().build());
        byte[] body = """
                {"entry":[{"changes":[
                  {"value":{"metadata":{"phone_number_id":"clinic-a"},"statuses":[
                    {"id":"wamid.a","status":"delivered","timestamp":"1792508400","recipient_id":"573001112233"},
                    {"id":"wamid.b","status":"failed","timestamp":"1792508410",
                     "errors":[{"code":131026,"title":"Message undeliverable"},{"code":2,"title":"Ignored"}]}]}},
                  {"value":{"metadata":{"phone_number_id":"clinic-b"},"statuses":[
                    {"id":"wamid.c","status":"read","timestamp":"1792508420"}]}}
                ]}]}
                """.getBytes(UTF_8);

        assertThat(reader.deliveryStatuses(body)).containsExactly(
                new WhatsAppDeliveryStatus("clinic-a", "wamid.a", "delivered",
                        Instant.ofEpochSecond(1792508400), null, null),
                new WhatsAppDeliveryStatus("clinic-a", "wamid.b", "failed",
                        Instant.ofEpochSecond(1792508410), 131026, "Message undeliverable"),
                new WhatsAppDeliveryStatus("clinic-b", "wamid.c", "read",
                        Instant.ofEpochSecond(1792508420), null, null));
    }
}
