package co.edu.unipamplona.villadent.modules.verification.infrastructure.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Verifies Meta's {@code X-Hub-Signature-256} header over the raw webhook body.
 */
@Component
public class WhatsAppSignatureVerifier {

    private static final String PREFIX = "sha256=";

    private final String appSecret;

    public WhatsAppSignatureVerifier(@Value("${app.whatsapp.app-secret:}") String appSecret) {
        this.appSecret = appSecret;
    }

    public boolean isValid(byte[] body, String signature) {
        if (appSecret == null || appSecret.isBlank() || body == null
                || signature == null || !signature.startsWith(PREFIX)) {
            return false;
        }
        String provided = signature.substring(PREFIX.length());
        byte[] expected = hmacHex(body).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, provided.getBytes(StandardCharsets.US_ASCII));
    }

    private String hmacHex(byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (Exception exception) {
            throw new IllegalStateException("HmacSHA256 is not available.", exception);
        }
    }
}
