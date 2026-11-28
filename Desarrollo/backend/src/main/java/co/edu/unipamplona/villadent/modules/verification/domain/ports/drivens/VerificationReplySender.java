package co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens;

/**
 * Optional courtesy reply sent after the patient's message verified the phone. It is best effort:
 * a failure never changes the verification outcome.
 */
public interface VerificationReplySender {

    void sendReply(String phone, String text);
}
