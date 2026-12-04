package co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers;

public interface ExchangeVerificationTokenUseCase {

    /**
     * Exchanges a verified verification id for the single use token that authorizes a public booking.
     * The result also says whether that phone already has an active appointment, so the site can
     * warn the patient before the booking is attempted (CP-RF07-06).
     */
    VerificationTokenResult exchange(String verificationId);

    record VerificationTokenResult(String verificationToken, boolean activeAppointment) {
    }
}
