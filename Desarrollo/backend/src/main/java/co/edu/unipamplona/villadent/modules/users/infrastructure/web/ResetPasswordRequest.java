package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import jakarta.validation.constraints.NotBlank;

/** Body of the public call that consumes the reset link. */
public record ResetPasswordRequest(
        @NotBlank(message = "El enlace para restablecer la contraseña es obligatorio.")
        String token,
        @NotBlank(message = "La contraseña es obligatoria.") String newPassword) {
}
