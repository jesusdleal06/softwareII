package co.edu.unipamplona.villadent.modules.users.infrastructure.security;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.RecoveryCodeFactory;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.TotpAuthenticator;
import co.edu.unipamplona.villadent.shared.mfa.Base32;
import co.edu.unipamplona.villadent.shared.mfa.RecoveryCodes;
import co.edu.unipamplona.villadent.shared.mfa.Totp;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import org.springframework.stereotype.Component;

/**
 * The algorithm behind the second factor, from {@code shared/mfa}: RFC 6238 with six
 * digits and thirty second steps, reading the secret in base32 and accepting one step
 * either side of the clock. The issuer of the authenticator entry is the name of the
 * product, so several accounts of the same app do not look alike in the phone.
 */
@Component
public class MfaCodeAdapter implements TotpAuthenticator, RecoveryCodeFactory {

    /** Label of the entry in the authenticator app. */
    public static final String ISSUER = "AgendaPro";

    @Override
    public String newSecret() {
        return Totp.newSecret();
    }

    @Override
    public String otpauthUrl(String secret, String accountName) {
        return "otpauth://totp/" + encode(ISSUER + ":" + accountName)
                + "?secret=" + encode(secret)
                + "&issuer=" + encode(ISSUER)
                + "&algorithm=SHA1&digits=" + Totp.DEFAULT_DIGITS
                + "&period=" + Totp.DEFAULT_STEP_SECONDS;
    }

    @Override
    public OptionalLong match(String secret, String code, Instant now, long lastUsedStep) {
        try {
            return Totp.match(
                    Base32.decode(secret), code, now, Totp.DEFAULT_STEP_SECONDS, Totp.DEFAULT_WINDOW, lastUsedStep);
        } catch (IllegalArgumentException unreadableSecret) {
            // A stored secret that cannot be decoded never validates a code: the account
            // falls back to the recovery codes and to the reset of an auxiliary.
            return OptionalLong.empty();
        }
    }

    @Override
    public List<String> newCodes() {
        return RecoveryCodes.newCodes();
    }

    @Override
    public String hash(String code) {
        return RecoveryCodes.hash(code);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
