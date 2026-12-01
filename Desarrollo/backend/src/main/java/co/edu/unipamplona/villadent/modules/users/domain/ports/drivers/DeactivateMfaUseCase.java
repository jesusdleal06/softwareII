package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/**
 * Removes the own second factor. It requires a valid code (of the app or a recovery
 * code) so a stolen session alone cannot strip the factor of its owner.
 */
public interface DeactivateMfaUseCase {

    /**
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidMfaCodeException
     *     when neither the app code nor a recovery code is valid
     * @throws co.edu.unipamplona.villadent.shared.error.ConflictException
     *     when the factor is not active
     */
    void deactivate(Long clinicId, Long userId, String code);
}
