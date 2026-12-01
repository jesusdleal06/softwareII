package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

/** An auxiliary asks for a new confirmation link of one account of their clinic. */
public interface ResendEmailVerificationUseCase {

    /**
     * Issues a new single use token and sends the link again. The account is looked up
     * inside the clinic of the request, so an account of another clinic is not found.
     *
     * @param requestedBy staff member asking for the resend
     * @throws co.edu.unipamplona.villadent.shared.error.NotFoundException when the
     *     account does not belong to the clinic of the request
     * @throws co.edu.unipamplona.villadent.modules.users.domain.error.EmailAlreadyVerifiedException
     *     when the account is already verified
     */
    ResentEmailVerification resend(Long userId, Long requestedBy);

    record ResentEmailVerification(String email) {
    }
}
