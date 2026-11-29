package co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens;

/**
 * Checks the {@code X-Hub-Signature-256} of a WhatsApp webhook call. The
 * signature covers the raw body exactly as it arrived, so callers must pass the
 * bytes they received and never a re-serialized payload.
 */
public interface WebhookSignatureVerifier {

    /**
     * True when the platform app secret is present. An unconfigured verifier
     * rejects everything: accepting unsigned traffic would let anyone post
     * events in the name of Meta.
     */
    boolean isConfigured();

    /** True only when the header matches the HMAC-SHA256 of the raw body. */
    boolean isValid(String signatureHeader, byte[] rawBody);
}
