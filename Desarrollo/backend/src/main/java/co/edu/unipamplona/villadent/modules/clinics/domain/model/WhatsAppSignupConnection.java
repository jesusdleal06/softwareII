package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import java.time.Instant;

/**
 * Persisted WhatsApp connection. The token and PIN are stored encrypted and are
 * never part of any HTTP response.
 */
public record WhatsAppSignupConnection(
        long clinicId,
        String phoneNumberId,
        String businessNumber,
        String wabaId,
        byte[] encryptedToken,
        byte[] encryptedPin,
        String origin,
        String state,
        String reminderTemplate,
        String confirmationTemplate,
        String verificationTemplate,
        String templateLanguage,
        Instant connectedAt,
        Instant disconnectedAt,
        String disconnectionReason,
        Instant createdAt
) {
}
