package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import java.time.Instant;
import java.util.OptionalLong;

/**
 * The TOTP side of the second factor, without naming the algorithm in the domain: the
 * implementation lives in {@code shared/mfa} (RFC 6238, six digits, 30 second steps,
 * one step either side).
 */
public interface TotpAuthenticator {

    /** A new shared secret, printed in base32 the way authenticator apps expect it. */
    String newSecret();

    /**
     * The {@code otpauth://} URL a QR code is drawn from, with the issuer and the
     * account of the user of the API.
     */
    String otpauthUrl(String secret, String accountName);

    /**
     * The step the submitted code belongs to, or empty when it does not match the
     * current window or is a step at or below {@code lastUsedStep} (replay).
     */
    OptionalLong match(String secret, String code, Instant now, long lastUsedStep);
}
