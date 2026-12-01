package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import jakarta.validation.constraints.NotBlank;

/** One code of the authenticator app, or one recovery code, for an action inside a session. */
public record MfaCodeRequest(@NotBlank(message = "El código es obligatorio.") String code) {
}
