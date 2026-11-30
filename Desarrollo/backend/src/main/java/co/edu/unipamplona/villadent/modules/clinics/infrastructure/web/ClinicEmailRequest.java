package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The SMTP mailbox of one clinic, as the platform screen types it (S4). `secret` is an
 * application password, never the password of the person who owns the account.
 */
public record ClinicEmailRequest(
        @NotBlank(message = "El servidor SMTP es obligatorio.")
        @Size(max = 255, message = "El servidor SMTP no puede superar 255 caracteres.")
        String host,
        @NotNull(message = "El puerto SMTP es obligatorio.")
        @Min(value = 1, message = "El puerto SMTP debe estar entre 1 y 65535.")
        @Max(value = 65535, message = "El puerto SMTP debe estar entre 1 y 65535.")
        Integer port,
        @NotBlank(message = "El usuario SMTP es obligatorio.")
        @Size(max = 255, message = "El usuario SMTP no puede superar 255 caracteres.")
        String user,
        @NotBlank(message = "La contraseña de aplicación es obligatoria.")
        String secret,
        @NotBlank(message = "El remitente es obligatorio.")
        @Size(max = 255, message = "El remitente no puede superar 255 caracteres.")
        String sender,
        @Size(max = 120, message = "El nombre del remitente no puede superar 120 caracteres.")
        String senderName) {
}
