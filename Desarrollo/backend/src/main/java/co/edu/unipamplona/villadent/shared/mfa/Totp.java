package co.edu.unipamplona.villadent.shared.mfa;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * RFC 4226 (HOTP) and RFC 6238 (TOTP) with HMAC-SHA1 and six digits: the shape every
 * authenticator app understands, implemented here instead of pulling a dependency in.
 *
 * <p>A TOTP code is the HOTP code of the time step: {@code floor(unixSeconds / 30)}.
 * The verification accepts the current step and one step either side, so a phone
 * whose clock drifts a few seconds still works, and refuses any step that was already
 * accepted for that account ({@code lastUsedStep}), which is what makes a code
 * single use inside its window.
 *
 * <p>The comparison is done with {@link MessageDigest#isEqual} so the answer does not
 * leak, through its timing, how many digits of the submitted code were right.
 */
public final class Totp {

    public static final int DEFAULT_DIGITS = 6;
    public static final int DEFAULT_STEP_SECONDS = 30;
    public static final int DEFAULT_WINDOW = 1;
    /** 160 bits, the secret length RFC 4226 recommends for HMAC-SHA1. */
    public static final int SECRET_BYTES = 20;

    private static final String ALGORITHM = "HmacSHA1";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Totp() {
    }

    /**
     * The HOTP code of one counter, zero padded to {@code digits}. The same method
     * serves RFC 4226 (a counter) and RFC 6238 (a time step).
     */
    public static String codeAt(byte[] secret, long step, int digits) {
        if (secret == null || secret.length == 0) {
            throw new IllegalArgumentException("El secreto del segundo factor es obligatorio.");
        }
        if (step < 0) {
            throw new IllegalArgumentException("El paso del segundo factor no puede ser negativo.");
        }
        if (digits < 1 || digits > 9) {
            throw new IllegalArgumentException("El código del segundo factor admite de 1 a 9 dígitos.");
        }
        byte[] digest = hmacSha1(secret, step);
        int offset = digest[digest.length - 1] & 0x0F;
        int binary = ((digest[offset] & 0x7F) << 24)
                | ((digest[offset + 1] & 0xFF) << 16)
                | ((digest[offset + 2] & 0xFF) << 8)
                | (digest[offset + 3] & 0xFF);
        int modulus = (int) Math.pow(10, digits);
        String code = Integer.toString(binary % modulus);
        return "0".repeat(digits - code.length()) + code;
    }

    /** The RFC 6238 time step of a moment: whole steps since the Unix epoch. */
    public static long stepAt(Instant at, int stepSeconds) {
        if (at == null) {
            throw new IllegalArgumentException("El instante del segundo factor es obligatorio.");
        }
        if (stepSeconds < 1) {
            throw new IllegalArgumentException("El paso del segundo factor debe ser positivo.");
        }
        return Math.floorDiv(at.getEpochSecond(), stepSeconds);
    }

    /** The step the code belongs to, or empty when it does not match the window. */
    public static OptionalLong match(byte[] secret, String code, Instant at, int stepSeconds, int window) {
        return match(secret, code, at, stepSeconds, window, Long.MIN_VALUE);
    }

    /**
     * Same as {@link #match(byte[], String, Instant, int, int)} but refusing any step
     * at or below {@code lastUsedStep}: a code cannot be replayed inside its window.
     */
    public static OptionalLong match(
            byte[] secret, String code, Instant at, int stepSeconds, int window, long lastUsedStep) {
        String submitted = code == null ? "" : code.trim();
        if (submitted.length() != DEFAULT_DIGITS || !submitted.chars().allMatch(Character::isDigit)) {
            return OptionalLong.empty();
        }
        long current = stepAt(at, stepSeconds);
        for (int offset = 0; offset <= Math.max(0, window); offset++) {
            OptionalLong previous = matchStep(secret, submitted, current - offset, lastUsedStep);
            if (previous.isPresent()) {
                return previous;
            }
            if (offset > 0) {
                OptionalLong next = matchStep(secret, submitted, current + offset, lastUsedStep);
                if (next.isPresent()) {
                    return next;
                }
            }
        }
        return OptionalLong.empty();
    }

    private static OptionalLong matchStep(byte[] secret, String submitted, long step, long lastUsedStep) {
        if (step < 0 || step <= lastUsedStep) {
            return OptionalLong.empty();
        }
        byte[] expected = codeAt(secret, step, DEFAULT_DIGITS).getBytes(StandardCharsets.US_ASCII);
        byte[] actual = submitted.getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, actual) ? OptionalLong.of(step) : OptionalLong.empty();
    }

    /** A new 160-bit secret, printed in base32 the way authenticator apps expect it. */
    public static String newSecret() {
        byte[] secret = new byte[SECRET_BYTES];
        RANDOM.nextBytes(secret);
        return Base32.encode(secret);
    }

    private static byte[] hmacSha1(byte[] secret, long step) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("No se pudo calcular el código del segundo factor.", exception);
        }
    }
}
