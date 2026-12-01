package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import jakarta.validation.constraints.NotBlank;

/** Second step of the login: the challenge of the password step plus the code. */
public record MfaLoginRequest(
        @NotBlank(message = "El paso del segundo factor es obligatorio.") String challenge,
        @NotBlank(message = "El código es obligatorio.") String code) {
}
