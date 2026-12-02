package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/** The signed-in account typed a current password that does not match its own. */
public class InvalidCurrentPasswordException extends DomainException {

    public static final String MESSAGE = "La contraseña actual no es correcta.";

    public InvalidCurrentPasswordException() {
        super("INVALID_CURRENT_PASSWORD", MESSAGE, 400);
    }
}
