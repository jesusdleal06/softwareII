package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/**
 * Public step that starts the self-service recovery: the address receives a one-use link
 * when it belongs to an active account of the clinic of the request.
 */
public interface RequestPasswordResetUseCase {

    /**
     * Never reveals whether the address exists: the caller answers 202 in every case.
     *
     * @param clinicId clinic resolved from the request; null sends nothing
     * @param email    address typed by the person that lost the password
     */
    void request(Long clinicId, String email);
}
