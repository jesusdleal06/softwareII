package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import java.time.Instant;

/**
 * WhatsApp connection status. Never carries the access token or the PIN.
 */
public record WhatsAppStatusResponse(
        boolean connected,
        String origin,
        String state,
        String wabaId,
        String phoneNumberId,
        String businessNumber,
        String reminderTemplate,
        String confirmationTemplate,
        String verificationTemplate,
        String templateLanguage,
        Instant connectedAt
) {
}
