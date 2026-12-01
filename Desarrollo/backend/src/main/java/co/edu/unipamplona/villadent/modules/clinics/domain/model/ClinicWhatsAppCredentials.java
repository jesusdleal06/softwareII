package co.edu.unipamplona.villadent.modules.clinics.domain.model;

/**
 * The WhatsApp credentials of one clinic with the token already decrypted, ready
 * for the sender. The token never leaves the backend.
 */
public record ClinicWhatsAppCredentials(
        Long clinicId,
        String phoneNumberId,
        String businessNumber,
        String token,
        String reminderTemplate,
        String verificationTemplate,
        String confirmationTemplate,
        String language,
        boolean active) {

    public ClinicWhatsAppCredentials {
        if (clinicId == null) {
            throw new IllegalArgumentException("El identificador de la clínica es obligatorio.");
        }
        if (phoneNumberId == null || phoneNumberId.isBlank()) {
            throw new IllegalArgumentException("El identificador del número de WhatsApp es obligatorio.");
        }
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("El token de WhatsApp es obligatorio.");
        }
    }

    /**
     * Masks the token: the record may end up in a log line or a debugger view,
     * and the decrypted token must never be readable there.
     */
    @Override
    public String toString() {
        return "ClinicWhatsAppCredentials[clinicId=" + clinicId
                + ", phoneNumberId=" + phoneNumberId
                + ", businessNumber=" + businessNumber
                + ", token=***"
                + ", reminderTemplate=" + reminderTemplate
                + ", verificationTemplate=" + verificationTemplate
                + ", confirmationTemplate=" + confirmationTemplate
                + ", language=" + language
                + ", active=" + active
                + "]";
    }
}
