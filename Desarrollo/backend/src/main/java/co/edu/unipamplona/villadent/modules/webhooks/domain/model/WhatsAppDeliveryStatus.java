package co.edu.unipamplona.villadent.modules.webhooks.domain.model;

import java.time.Instant;

/** A receipt and the business number id from the same webhook change. */
public record WhatsAppDeliveryStatus(
        String phoneNumberId, String messageId, String status, Instant timestamp,
        Integer errorCode, String errorTitle) {
}
