package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

/**
 * Replaces the password of an account of any clinic, for the platform administrator. It
 * is a port of its own because the platform acts outside the tenant of the request: the
 * row of another clinic is reached with the clinic as an explicit argument.
 */
public interface PlatformPasswordReset {

    /**
     * Stores the BCrypt hash of a temporary password and flags the account as one that
     * must change it before anything else.
     *
     * @throws co.edu.unipamplona.villadent.shared.error.NotFoundException
     *     when that clinic has no such account
     */
    void applyTemporaryPassword(Long clinicId, Long userId, String passwordHash);
}
