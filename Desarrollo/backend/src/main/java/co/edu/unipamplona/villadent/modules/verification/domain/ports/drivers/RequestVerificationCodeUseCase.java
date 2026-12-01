package co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers;

import java.time.Instant;

public interface RequestVerificationCodeUseCase {

    /**
     * Starts a verification. The backend sends nothing: the response carries the code so the patient
     * can send it from WhatsApp, and the opaque id used later to exchange it for a token.
     */
    VerificationChallenge request(RequestCodeCommand command);

    record RequestCodeCommand(String phone, String clientIp) {
    }

    record VerificationChallenge(String verificationId, String code, Instant expiresAt) {
    }
}
