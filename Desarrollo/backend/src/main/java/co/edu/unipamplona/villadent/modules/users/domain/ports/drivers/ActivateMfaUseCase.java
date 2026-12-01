package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/**
 * Turns a configured factor into an active one. Only a valid code of the authenticator
 * app activates it: a factor that was never proven would lock its owner out on the next
 * login.
 */
public interface ActivateMfaUseCase {

    /**
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.InvalidMfaCodeException
     *     when the code does not match; nothing is activated
     * @throws co.edu.unipamplona.villadent.shared.error.ConflictException
     *     when there is nothing configured to activate, or it is already active
     */
    void activate(Long clinicId, Long userId, String code);
}
