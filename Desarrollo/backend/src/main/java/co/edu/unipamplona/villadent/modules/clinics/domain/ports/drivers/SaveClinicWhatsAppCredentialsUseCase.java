package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface SaveClinicWhatsAppCredentialsUseCase {

    /** The token is encrypted at rest and never leaves the application again. */
    ClinicWhatsAppCredentialsResult save(long clinicId, SaveClinicWhatsAppCredentialsCommand command);

    record SaveClinicWhatsAppCredentialsCommand(
            String phoneNumberId,
            String businessNumber,
            String token,
            String reminderTemplate,
            String verificationTemplate,
            String confirmationTemplate,
            String templateLanguage,
            Long createdBy) {
    }

    record ClinicWhatsAppCredentialsResult(
            long clinicId,
            String phoneNumberId,
            String businessNumber,
            String reminderTemplate,
            String verificationTemplate,
            String confirmationTemplate,
            String templateLanguage,
            boolean active) {
    }
}
