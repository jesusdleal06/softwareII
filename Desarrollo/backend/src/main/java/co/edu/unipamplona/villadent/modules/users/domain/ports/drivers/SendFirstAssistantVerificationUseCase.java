package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/**
 * Issues and delivers the confirmation link of the first auxiliary of a clinic that
 * another module has just created.
 *
 * <p>It exists as its own use case because the clinic is created from the platform panel,
 * where the request has no clinic in context: the token and the account belong to the new
 * clinic, so somebody has to select it. That plumbing lives in the implementation, which
 * keeps the use case of the {@code clinics} module free of the tenancy of this module.
 */
public interface SendFirstAssistantVerificationUseCase {

    /**
     * @param clinicId the clinic that was just created; the token is written under it.
     * @param email the address of the first auxiliary, already normalized by its factory.
     */
    void sendToFirstAssistant(Long clinicId, String email);

    /**
     * Reissues the link of the clinic's pending auxiliary, so a lost, expired, never
     * delivered or failed invitation can be recovered without recreating the clinic.
     *
     * <p>The account is resolved from the clinic itself, because the platform panel only has
     * the {@code id} the creation answered with — including the answer that reported the
     * invitation as undelivered. That id is the whole credential the recovery path needs.
     *
     * @param clinicId the clinic whose pending auxiliary must receive a new link.
     * @throws co.edu.unipamplona.villadent.shared.error.NotFoundException
     *         when the clinic has no auxiliary account at all.
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.EmailAlreadyVerifiedException
     *         when the account it does have already confirmed its address.
     */
    void resendToPendingAssistant(Long clinicId);
}
