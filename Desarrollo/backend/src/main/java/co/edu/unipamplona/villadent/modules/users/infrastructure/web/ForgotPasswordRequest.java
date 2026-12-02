package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import jakarta.validation.constraints.NotBlank;

/** Body of the public request that starts the password recovery. */
public record ForgotPasswordRequest(
        @NotBlank(message = "El correo es obligatorio.") String email) {
}
