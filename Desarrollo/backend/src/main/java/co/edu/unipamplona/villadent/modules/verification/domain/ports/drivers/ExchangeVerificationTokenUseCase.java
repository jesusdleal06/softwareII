package co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers;

public interface ExchangeVerificationTokenUseCase {

    /**
     * Exchanges a verified verification id for the single use token that authorizes a public booking.
     */
    VerificationTokenResult exchange(String verificationId);

    record VerificationTokenResult(String verificationToken) {
    }
}
