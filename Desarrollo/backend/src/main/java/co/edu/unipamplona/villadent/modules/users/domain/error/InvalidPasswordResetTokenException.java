package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * The reset link does not work: it expired, it was already used or it never existed. All
 * three cases answer the same on purpose, so a stranger holding a random token learns
 * nothing about the accounts.
 */
public class InvalidPasswordResetTokenException extends DomainException {

    public static final String MESSAGE =
            "El enlace para restablecer la contraseña venció o ya se usó. Solicita uno nuevo.";

    public InvalidPasswordResetTokenException() {
        super("INVALID_PASSWORD_RESET_TOKEN", MESSAGE, 400);
    }
}
