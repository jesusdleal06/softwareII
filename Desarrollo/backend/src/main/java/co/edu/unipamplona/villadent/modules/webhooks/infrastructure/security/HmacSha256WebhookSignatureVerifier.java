package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.security;

import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WebhookSignatureVerifier;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Meta signs every webhook call with the app secret of the platform, because a
 * single Meta app serves all the clinics (spec 5.6). The header carries
 * {@code sha256=<hex>} of the HMAC-SHA256 over the raw body.
 *
 * <p>The secret comes from {@code app.whatsapp.app-secret}. While it is empty
 * every call is rejected: there is no way to tell a real event from a forged one.
 */
public final class HmacSha256WebhookSignatureVerifier implements WebhookSignatureVerifier {

    private static final String ALGORITHM = "HmacSHA256";
    private static final String PREFIX = "sha256=";

    private final String secret;

    public HmacSha256WebhookSignatureVerifier(String secret) {
        this.secret = secret == null ? "" : secret;
    }

    @Override
    public boolean isConfigured() {
        return !secret.isBlank();
    }

    @Override
    public boolean isValid(String signatureHeader, byte[] rawBody) {
        if (!isConfigured() || signatureHeader == null || rawBody == null) {
            return false;
        }
        String header = signatureHeader.trim();
        if (!header.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return false;
        }
        byte[] provided;
        try {
            provided = HexFormat.of().parseHex(header.substring(PREFIX.length()));
        } catch (IllegalArgumentException notHexadecimal) {
            return false;
        }
        // Constant time comparison, so the response time never leaks how much of
        // the signature a forged request guessed right.
        return MessageDigest.isEqual(hmac(rawBody), provided);
    }

    private byte[] hmac(byte[] rawBody) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return mac.doFinal(rawBody);
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException("HmacSHA256 no está disponible.", unavailable);
        }
    }
}
