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
        if (businessNumber == null || businessNumber.isBlank()) {
            throw new IllegalArgumentException("El número de negocio de WhatsApp es obligatorio.");
        }
        if (encryptedToken == null) {
            throw new IllegalArgumentException("El token de WhatsApp es obligatorio.");
        }
        if (reminderTemplate == null || reminderTemplate.isBlank()) {
            throw new IllegalArgumentException("La plantilla de recordatorio es obligatoria.");
        }
        if (language == null || language.isBlank()) {
            throw new IllegalArgumentException("El idioma de la plantilla es obligatorio.");
        }
    }
}
