package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateClinicRequest(
        @NotBlank(message = "El identificador de la clínica es obligatorio.")
        @Size(max = 63, message = "El identificador de la clínica no puede superar 63 caracteres.")
        @Pattern(
                regexp = "^[a-z0-9]([a-z0-9-]*[a-z0-9])?$",
                message = "El identificador solo admite minúsculas, números y guiones.")
        String slug,
        @NotBlank(message = "El nombre de la clínica es obligatorio.")
        @Size(max = 150, message = "El nombre de la clínica no puede superar 150 caracteres.")
        String name,
        @NotBlank(message = "El nombre corto de la clínica es obligatorio.")
        @Size(max = 60, message = "El nombre corto no puede superar 60 caracteres.")
        String shortName,
        @NotBlank(message = "La zona horaria de la clínica es obligatoria.")
        String timeZone,
        @NotBlank(message = "El código de país de la clínica es obligatorio.")
        @Size(max = 4, message = "El código de país no es válido.")
        String countryCode,
        @NotBlank(message = "El prefijo de la cita es obligatorio.")
        @Size(max = 6, message = "El prefijo de la cita no puede superar 6 caracteres.")
        String appointmentPrefix,
        @NotNull(message = "El primer auxiliar es obligatorio.")
        @Valid
        FirstAssistantRequest firstAssistant) {

    public record FirstAssistantRequest(
            @NotBlank(message = "El nombre del auxiliar es obligatorio.")
            @Size(max = 255, message = "El nombre del auxiliar no puede superar 255 caracteres.")
            String name,
            @NotBlank(message = "El correo del auxiliar es obligatorio.")
            @Size(max = 255, message = "El correo del auxiliar no puede superar 255 caracteres.")
            String email,
            @NotBlank(message = "La contraseña del auxiliar es obligatoria.")
            String password) {
    }
}
