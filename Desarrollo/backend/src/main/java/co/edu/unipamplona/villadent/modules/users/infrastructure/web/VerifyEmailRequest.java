package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import jakarta.validation.constraints.NotBlank;

/** Body of the public confirmation of a staff email address. */
public record VerifyEmailRequest(
        @NotBlank(message = "El enlace de verificación es obligatorio.") String token) {
}
