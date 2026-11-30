package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * The account exists and its password is right, but its email address was never
 * confirmed. Only reached when the clinic has a mailbox that could send the link.
 */
public class EmailNotVerifiedException extends DomainException {

    public static final String MESSAGE = "Debes verificar tu correo antes de ingresar.";

    public EmailNotVerifiedException() {
        super("EMAIL_NOT_VERIFIED", MESSAGE, 403);
    }
}
