package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/** The platform administrator's backup: it hands out a temporary password. */
public interface ResetPlatformStaffPasswordUseCase {

    /**
     * Replaces the password of one account of one clinic and flags it as temporary.
     *
     * @return the temporary password, shown once in the answer and never stored in clear
     * @throws co.edu.unipamplona.villadent.shared.error.NotFoundException
     *     when that clinic has no such account
     */
    String reset(Long clinicId, Long userId);
}
