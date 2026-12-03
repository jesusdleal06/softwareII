package co.edu.unipamplona.villadent.modules.clinics.domain.model;

public record WhatsAppCredentials(
        String phoneNumberId,
        String businessNumber,
        byte[] encryptedToken,
        String reminderTemplate,
        String verificationTemplate,
        String confirmationTemplate,
        String language,
        boolean active) {

    public WhatsAppCredentials {
        if (phoneNumberId == null || phoneNumberId.isBlank()) {
            throw new IllegalArgumentException("El identificador del número de WhatsApp es obligatorio.");
        }
        if (encryptedToken == null) {
            throw new IllegalArgumentException("El token de WhatsApp es obligatorio.");
        }
        if (language == null || language.isBlank()) {
            throw new IllegalArgumentException("El idioma de la plantilla es obligatorio.");
        }
    }
}
