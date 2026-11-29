package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.security;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Meta signs the raw body of every event with the app secret of the platform.
 * The comparison is byte for byte over HMAC-SHA256, and an unconfigured secret
 * must never turn into "accept everything".
 */
class HmacSha256WebhookSignatureVerifierTest {

    private static final String SECRET = "plataforma-app-secret";
    private static final String BODY = """
            {"object":"whatsapp_business_account","entry":[{"changes":[]}]}""";

    @Test
    @DisplayName("The signature of the raw body is accepted")
    void acceptsTheSignatureOfTheRawBody() {
        HmacSha256WebhookSignatureVerifier verifier = new HmacSha256WebhookSignatureVerifier(SECRET);

        assertThat(verifier.isConfigured()).isTrue();
        assertThat(verifier.isValid(signatureOf(SECRET, bytes(BODY)), bytes(BODY))).isTrue();
    }

    @Test
    @DisplayName("A body changed after signing is rejected")
    void rejectsATamperedBody() {
        HmacSha256WebhookSignatureVerifier verifier = new HmacSha256WebhookSignatureVerifier(SECRET);
        String signature = signatureOf(SECRET, bytes(BODY));

        assertThat(verifier.isValid(signature, bytes(BODY.replace("entry", "entry ")))).isFalse();
    }

    @Test
    @DisplayName("A signature made with another secret is rejected")
    void rejectsASignatureOfAnotherSecret() {
        HmacSha256WebhookSignatureVerifier verifier = new HmacSha256WebhookSignatureVerifier(SECRET);

        assertThat(verifier.isValid(signatureOf("otro-secreto", bytes(BODY)), bytes(BODY))).isFalse();
    }

    @Test
    @DisplayName("A missing, prefixed or non hexadecimal signature is rejected")
    void rejectsMalformedSignatures() {
        HmacSha256WebhookSignatureVerifier verifier = new HmacSha256WebhookSignatureVerifier(SECRET);
        String valid = signatureOf(SECRET, bytes(BODY));

        assertThat(verifier.isValid(null, bytes(BODY))).isFalse();
        assertThat(verifier.isValid("", bytes(BODY))).isFalse();
        assertThat(verifier.isValid(valid.substring("sha256=".length()), bytes(BODY))).isFalse();
        assertThat(verifier.isValid("sha256=no-es-hexadecimal", bytes(BODY))).isFalse();
        assertThat(verifier.isValid("sha256=", bytes(BODY))).isFalse();
    }

    @Test
    @DisplayName("An empty app secret rejects every body instead of accepting unsigned traffic")
    void anEmptySecretRejectsEverything() {
        for (String secret : new String[] {null, "", "   "}) {
            HmacSha256WebhookSignatureVerifier verifier = new HmacSha256WebhookSignatureVerifier(secret);

            assertThat(verifier.isConfigured()).isFalse();
            // A well formed header, of the shape an attacker or a clinic would send.
            assertThat(verifier.isValid("sha256=" + "0".repeat(64), bytes(BODY))).isFalse();
            assertThat(verifier.isValid(signatureOf(SECRET, bytes(BODY)), bytes(BODY))).isFalse();
        }
    }

    private static byte[] bytes(String text) {
        return text.getBytes(UTF_8);
    }

    /** The {@code X-Hub-Signature-256} header of Meta: {@code sha256=<hex>}. */
    static String signatureOf(String secret, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA256"));
            return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
