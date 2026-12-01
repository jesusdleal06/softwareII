package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

/** The token is never part of this response. */
public record ClinicWhatsAppResponse(
        long clinicId,
        String phoneNumberId,
        String businessNumber,
        String reminderTemplate,
        String verificationTemplate,
        String confirmationTemplate,
        String templateLanguage,
        boolean active) {
}
