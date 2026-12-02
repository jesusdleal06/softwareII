package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/** The new password does not satisfy the rule stated by {@code PasswordPolicy}. */
public class InvalidPasswordException extends DomainException {

    public static final String MESSAGE = "La contraseña debe tener al menos 8 caracteres.";

    public InvalidPasswordException() {
        super("INVALID_PASSWORD", MESSAGE, 400);
    }
}
