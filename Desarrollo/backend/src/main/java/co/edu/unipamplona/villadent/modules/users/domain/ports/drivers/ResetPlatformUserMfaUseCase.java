package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/**
 * Reset of the second factor of any staff member of any clinic, for the platform
 * administrator. The clinic comes as an argument because the session of the platform
 * belongs to none.
 */
public interface ResetPlatformUserMfaUseCase {

    void reset(Long clinicId, Long userId);
}
