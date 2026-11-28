package co.edu.unipamplona.villadent.modules.users.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * A clinic endpoint tried to create a platform account.
 *
 * <p>Platform accounts (role {@code PLATAFORMA}) are only provisioned by the
 * bootstrap and, later, by platform-only endpoints (spec 5.3). A clinic
 * assistant must never be able to grant platform administration to an account.
 */
public class PlatformRoleNotAssignableException extends DomainException {

    public static final String MESSAGE =
            "Una cuenta de clínica no puede crear ni asignar el rol de plataforma.";

    public PlatformRoleNotAssignableException() {
        super("PLATFORM_ROLE_NOT_ASSIGNABLE", MESSAGE, 403);
    }
}
