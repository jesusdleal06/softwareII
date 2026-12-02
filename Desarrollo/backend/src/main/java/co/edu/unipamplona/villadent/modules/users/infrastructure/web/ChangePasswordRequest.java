package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import jakarta.validation.constraints.NotBlank;

/** Body of the change of the own password with the session open. */
public record ChangePasswordRequest(
        @NotBlank(message = "La contraseña actual es obligatoria.") String currentPassword,
        @NotBlank(message = "La contraseña nueva es obligatoria.") String newPassword) {
}
