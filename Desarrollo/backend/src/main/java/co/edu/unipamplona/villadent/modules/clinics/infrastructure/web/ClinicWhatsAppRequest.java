package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClinicWhatsAppRequest(
        @NotBlank(message = "El identificador del número de WhatsApp es obligatorio.")
        @Size(max = 40, message = "El identificador del número no puede superar 40 caracteres.")
        String phoneNumberId,
        @NotBlank(message = "El número de negocio es obligatorio.")
        @Size(max = 20, message = "El número de negocio no puede superar 20 caracteres.")
        String businessNumber,
        @NotBlank(message = "El token de WhatsApp es obligatorio.")
        String token,
        @NotBlank(message = "La plantilla de recordatorio es obligatoria.")
        @Size(max = 100, message = "La plantilla no puede superar 100 caracteres.")
        String reminderTemplate,
        @Size(max = 100, message = "La plantilla de verificación no puede superar 100 caracteres.")
        String verificationTemplate,
        @Size(max = 100, message = "La plantilla de confirmación no puede superar 100 caracteres.")
        String confirmationTemplate,
        @Size(max = 10, message = "El idioma no puede superar 10 caracteres.")
        String templateLanguage) {
}
