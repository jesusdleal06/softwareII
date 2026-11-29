package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppWebhookReader;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Parses the verified webhook body with the application {@link ObjectMapper}.
 * A body that is not the JSON Meta documents is not an error: it carries no phone
 * number id, so the event is acknowledged and ignored (CP-RF14-11).
 */
@Component
public class JacksonWhatsAppWebhookReader implements WhatsAppWebhookReader {

    private final ObjectMapper objectMapper;

    public JacksonWhatsAppWebhookReader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<String> phoneNumberId(byte[] rawBody) {
        if (rawBody == null || rawBody.length == 0) {
            return Optional.empty();
        }
        try {
            return objectMapper.readValue(rawBody, WhatsAppWebhookPayload.class).firstPhoneNumberId();
        } catch (RuntimeException malformed) {
            return Optional.empty();
        }
    }
}
