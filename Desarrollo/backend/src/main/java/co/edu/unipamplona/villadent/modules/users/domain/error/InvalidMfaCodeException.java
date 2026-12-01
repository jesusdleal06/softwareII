package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * The code of the second factor is wrong, expired or was already used. The same answer
 * covers the three cases and also a recovery code that is not valid, so a stranger
 * learns nothing about the account.
 *
 * <p>The status depends on what the code was protecting, and that is the only
 * difference between the two ways of building it:
 *
 * <ul>
 *   <li>{@link #InvalidMfaCodeException()} — {@code 401}: the code was the only
 *       credential of the call ({@code POST /api/v1/auth/login/mfa}).</li>
 *   <li>{@link #confirmation()} — {@code 400}: the caller already has a session and is
 *       confirming an action with its own factor (activate, deactivate). A wrong code
 *       there is bad input, not a failed authentication.</li>
 * </ul>
 */
public class InvalidMfaCodeException extends DomainException {

    public static final String MESSAGE = "El código no es válido o ya venció.";

    private InvalidMfaCodeException(int status) {
        super("INVALID_MFA_CODE", MESSAGE, status);
    }

    /** Wrong code at the second step of the login: no session is opened. */
    public InvalidMfaCodeException() {
        this(401);
    }

    /** Wrong code while confirming an action inside a session. */
    public static InvalidMfaCodeException confirmation() {
        return new InvalidMfaCodeException(400);
    }
}
