package co.edu.unipamplona.villadent.shared.mfa;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The recovery codes of the second factor: ten codes of ten symbols, handed out once
 * and stored only as their SHA-256 hash.
 *
 * <p>Each code is 40 random bits printed in base32 and shown grouped in two halves
 * ({@code ABCD-EFGH}) because it is copied onto paper. {@link #normalize(String)}
 * removes the dash, the spaces and the case, so what the staff types back matches the
 * hash of what was printed without asking them to be exact.
 */
public final class RecoveryCodes {

    /** Codes handed out when the factor is configured. */
    public static final int COUNT = 10;

    /** 40 bits: eight base32 symbols, short enough to copy by hand, wide enough to guess-proof. */
    private static final int CODE_BYTES = 5;
    private static final int CODE_SYMBOLS = 8;
    private static final char SEPARATOR = '-';
    private static final SecureRandom RANDOM = new SecureRandom();

    private RecoveryCodes() {
    }

    /** Ten distinct codes, in the order they must be shown to the user. */
    public static List<String> newCodes() {
        Set<String> codes = new LinkedHashSet<>();
        while (codes.size() < COUNT) {
            codes.add(grouped(Base32.encode(randomBytes())));
        }
        return List.copyOf(codes);
    }

    /** Upper case, without separators: the form that is hashed and compared. */
    public static String normalize(String code) {
        if (code == null) {
            return "";
        }
        StringBuilder normalized = new StringBuilder(code.length());
        for (char symbol : code.toCharArray()) {
            if (Character.isLetterOrDigit(symbol)) {
                normalized.append(Character.toUpperCase(symbol));
            }
        }
        return normalized.toString().toUpperCase(Locale.ROOT);
    }

    /** SHA-256, lower case hexadecimal, of the normalized code. */
    public static String hash(String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(normalize(code).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(Character.forDigit((value >> 4) & 0x0F, 16));
                hex.append(Character.forDigit(value & 0x0F, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("No se pudo calcular el hash del código de recuperación.", exception);
        }
    }

    private static byte[] randomBytes() {
        byte[] bytes = new byte[CODE_BYTES];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    private static String grouped(String code) {
        List<String> halves = new ArrayList<>(2);
        for (int index = 0; index < code.length(); index += CODE_SYMBOLS / 2) {
            halves.add(code.substring(index, index + CODE_SYMBOLS / 2));
        }
        return String.join(String.valueOf(SEPARATOR), halves);
    }
}
