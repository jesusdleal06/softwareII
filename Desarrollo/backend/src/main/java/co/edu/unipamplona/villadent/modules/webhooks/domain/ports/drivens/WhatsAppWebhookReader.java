package co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens;

import java.util.Optional;

/**
 * Reads the routing data of a WhatsApp webhook body. Receives the raw bytes that
 * arrived, already verified, so the reader never has to re-serialize the payload
 * to find the clinic.
 */
public interface WhatsAppWebhookReader {

    /**
     * The first {@code metadata.phone_number_id} of the event, or empty when the
     * body has no entry, no metadata or is not the JSON Meta documents.
     */
    Optional<String> phoneNumberId(byte[] rawBody);
}
