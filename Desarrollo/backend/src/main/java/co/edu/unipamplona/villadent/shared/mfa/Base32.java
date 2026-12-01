package co.edu.unipamplona.villadent.shared.mfa;

import java.io.ByteArrayOutputStream;
import java.util.Objects;

/**
 * RFC 4648 base32 without padding: the alphabet authenticator apps print as the
 * shared secret, and the one the {@code otpauth://} URL carries.
 *
 * <p>Writing the secret by hand is common, so decoding ignores spaces, tabs, dashes
 * and the padding character and accepts lower case. Anything else is rejected with
 * {@link IllegalArgumentException}, so a corrupted stored secret is reported instead
 * of being silently decoded into a different key.
 */
public final class Base32 {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int BITS_PER_CHARACTER = 5;
    private static final int[] VALUES = new int[128];

    static {
        java.util.Arrays.fill(VALUES, -1);
        for (int index = 0; index < ALPHABET.length(); index++) {
            char symbol = ALPHABET.charAt(index);
            VALUES[symbol] = index;
            VALUES[Character.toLowerCase(symbol)] = index;
        }
    }

    private Base32() {
    }

    public static String encode(byte[] data) {
        Objects.requireNonNull(data, "data");
        StringBuilder encoded = new StringBuilder((data.length * 8 + BITS_PER_CHARACTER - 1) / BITS_PER_CHARACTER);
        int buffer = 0;
        int bits = 0;
        for (byte value : data) {
            buffer = (buffer << 8) | (value & 0xFF);
            bits += 8;
            while (bits >= BITS_PER_CHARACTER) {
                encoded.append(ALPHABET.charAt((buffer >> (bits - BITS_PER_CHARACTER)) & 0x1F));
                bits -= BITS_PER_CHARACTER;
            }
        }
        if (bits > 0) {
            encoded.append(ALPHABET.charAt((buffer << (BITS_PER_CHARACTER - bits)) & 0x1F));
        }
        return encoded.toString();
    }

    public static byte[] decode(String text) {
        if (text == null) {
            throw new IllegalArgumentException("El secreto en base32 es obligatorio.");
        }
        ByteArrayOutputStream decoded = new ByteArrayOutputStream(text.length() * BITS_PER_CHARACTER / 8);
        int buffer = 0;
        int bits = 0;
        for (char symbol : text.toCharArray()) {
            if (symbol == ' ' || symbol == '\t' || symbol == '-' || symbol == '=') {
                continue;
            }
            int value = symbol < VALUES.length ? VALUES[symbol] : -1;
            if (value < 0) {
                throw new IllegalArgumentException("El secreto en base32 tiene un carácter no válido.");
            }
            buffer = (buffer << BITS_PER_CHARACTER) | value;
            bits += BITS_PER_CHARACTER;
            if (bits >= 8) {
                decoded.write((buffer >> (bits - 8)) & 0xFF);
                bits -= 8;
            }
        }
        return decoded.toByteArray();
    }
}
