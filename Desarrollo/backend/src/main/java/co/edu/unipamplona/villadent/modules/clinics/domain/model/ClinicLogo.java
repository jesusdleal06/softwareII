package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicLogoTooLargeException;
import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicLogoException;

/**
 * A logo the auxiliary uploaded, recognized by its magic bytes and never by the
 * name or the content type the browser declared.
 */
public final class ClinicLogo {

    /** The same limit the dentist photo uses (spec 6.3). */
    public static final int MAX_BYTES = 5 * 1024 * 1024;

    private final byte[] bytes;
    private final String contentType;

    private ClinicLogo(byte[] bytes, String contentType) {
        this.bytes = bytes;
        this.contentType = contentType;
    }

    public static ClinicLogo of(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new InvalidClinicLogoException();
        }
        if (bytes.length > MAX_BYTES) {
            throw new ClinicLogoTooLargeException();
        }
        return new ClinicLogo(bytes.clone(), detectContentType(bytes));
    }

    public byte[] bytes() {
        return bytes.clone();
    }

    public String contentType() {
        return contentType;
    }

    private static String detectContentType(byte[] bytes) {
        if (matches(bytes, 0, 0xff, 0xd8, 0xff)) {
            return "image/jpeg";
        }
        if (matches(bytes, 0, 0x89, 'P', 'N', 'G')) {
            return "image/png";
        }
        if (matches(bytes, 0, 'R', 'I', 'F', 'F') && matches(bytes, 8, 'W', 'E', 'B', 'P')) {
            return "image/webp";
        }
        throw new InvalidClinicLogoException();
    }

    private static boolean matches(byte[] bytes, int offset, int... expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int index = 0; index < expected.length; index++) {
            if (Byte.toUnsignedInt(bytes[offset + index]) != expected[index]) {
                return false;
            }
        }
        return true;
    }
}
