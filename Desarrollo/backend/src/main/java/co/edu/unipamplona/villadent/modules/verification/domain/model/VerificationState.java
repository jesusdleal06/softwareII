package co.edu.unipamplona.villadent.modules.verification.domain.model;

/**
 * Lifecycle of a phone verification: the patient starts it, sends the code from WhatsApp and then
 * exchanges the verified id for a single use booking token.
 */
public enum VerificationState {
    PENDING,
    VERIFIED,
    CONSUMED
}
