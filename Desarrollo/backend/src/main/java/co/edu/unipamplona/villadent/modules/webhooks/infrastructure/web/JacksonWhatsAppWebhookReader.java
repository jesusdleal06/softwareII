package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.web;

import co.edu.unipamplona.villadent.modules.webhooks.domain.model.InboundWhatsAppMessage;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppAccountEvent;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppDeliveryStatus;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppInboundMessageReader;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppWebhookReader;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Parses the verified webhook body with the application {@link ObjectMapper}.
 * A body that is not the JSON Meta documents is not an error: it carries no phone
 * number id and no messages, so the event is acknowledged and ignored (CP-RF14-11).
 */
@Component
public class JacksonWhatsAppWebhookReader implements WhatsAppWebhookReader, WhatsAppInboundMessageReader {

    private final ObjectMapper objectMapper;

    public JacksonWhatsAppWebhookReader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<String> phoneNumberId(byte[] rawBody) {
        return payload(rawBody).flatMap(WhatsAppWebhookPayload::firstPhoneNumberId);
    }

    @Override
    public Optional<WhatsAppAccountEvent> accountEvent(byte[] rawBody) {
        return payload(rawBody).flatMap(WhatsAppWebhookPayload::accountEvent);
    }

    @Override
    public List<WhatsAppDeliveryStatus> deliveryStatuses(byte[] rawBody) {
        return payload(rawBody).map(WhatsAppWebhookPayload::deliveryStatuses).orElseGet(List::of);
    }

    @Override
    public List<InboundWhatsAppMessage> textMessages(byte[] rawBody) {
        return payload(rawBody)
                .map(WhatsAppWebhookPayload::textMessages)
                .orElseGet(List::of)
                .stream()
                .map(message -> new InboundWhatsAppMessage(message.from(), message.text().body()))
                .toList();
    }

    private Optional<WhatsAppWebhookPayload> payload(byte[] rawBody) {
        if (rawBody == null || rawBody.length == 0) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(rawBody, WhatsAppWebhookPayload.class));
        } catch (RuntimeException malformed) {
            return Optional.empty();
        }
    }
}
