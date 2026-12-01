package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

/**
 * Reset of the second factor of an account of any clinic, for the platform
 * administrator. It is a port of its own because the platform acts outside the tenant
 * of the request: the row of another clinic is reached through the platform pool, with
 * the clinic as an explicit argument instead of the clinic of the session.
 */
public interface PlatformMfaReset {

    /**
     * Removes the factor of one account of one clinic. Its own method name, not an
     * overload of the tenant scoped reset: the clinic is an argument here instead of
     * the clinic of the session.
     *
     * @throws co.edu.unipamplona.villadent.shared.error.NotFoundException
     *     when that clinic has no such account
     */
    void resetInClinic(Long clinicId, Long userId);
}
