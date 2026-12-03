package co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppAccountEvent;

import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppDeliveryStatus;
import java.util.List;
import java.util.Optional;

/**
 * Reads the routing information of a verified WhatsApp webhook body.
 */
public interface WhatsAppWebhookReader {

    Optional<String> phoneNumberId(byte[] rawBody);

    Optional<WhatsAppAccountEvent> accountEvent(byte[] rawBody);

    List<WhatsAppDeliveryStatus> deliveryStatuses(byte[] rawBody);
}
