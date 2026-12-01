package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * The challenge of the second step cannot be trusted: it expired, it was altered or it
 * was never one. The session token is not issued, and the person has to sign in again
 * because the challenge always dies before the session does.
 */
public class InvalidMfaChallengeException extends DomainException {

    public static final String MESSAGE =
            "El paso del segundo factor venció. Ingresa de nuevo con tu correo y contraseña.";

    public InvalidMfaChallengeException() {
        super("INVALID_MFA_CHALLENGE", MESSAGE, 401);
    }
}
