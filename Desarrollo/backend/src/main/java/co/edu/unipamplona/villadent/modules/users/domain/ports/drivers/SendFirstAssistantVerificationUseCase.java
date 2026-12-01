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
     * Issues a new link for an assistant that has not confirmed its address yet, so a lost,
     * expired or never delivered invitation can be recovered without recreating the clinic.
     *
     * @param clinicId the clinic the account belongs to.
     * @param userId the assistant to reissue the link for; it must still be pending.
     */
    void resendToAssistant(Long clinicId, Long userId);
}
