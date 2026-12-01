package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/** The account already proved its address, so there is nothing to resend. */
public class EmailAlreadyVerifiedException extends DomainException {

    public static final String MESSAGE = "El correo de este usuario ya está verificado.";

    public EmailAlreadyVerifiedException() {
        super("EMAIL_ALREADY_VERIFIED", MESSAGE, 409);
    }
}
