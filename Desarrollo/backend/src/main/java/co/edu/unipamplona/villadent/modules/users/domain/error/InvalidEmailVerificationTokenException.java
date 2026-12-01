package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * The link does not confirm anything: it expired, it was already used or it never
 * existed. The three cases answer the same on purpose, so a stranger holding a random
 * token learns nothing about the accounts.
 */
public class InvalidEmailVerificationTokenException extends DomainException {

    public static final String MESSAGE =
            "El enlace de verificación venció o ya se usó. Solicita uno nuevo.";

    public InvalidEmailVerificationTokenException() {
        super("INVALID_EMAIL_VERIFICATION_TOKEN", MESSAGE, 400);
    }
}
