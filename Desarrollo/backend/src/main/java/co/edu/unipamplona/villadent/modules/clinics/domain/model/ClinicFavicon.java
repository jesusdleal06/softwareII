package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicFaviconTooLargeException;
import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicFaviconException;

/**
 * The browser tab icon of the clinic, recognized by its magic bytes and never by
 * the name or the content type the browser declared. It is uploaded apart from the
 * logo, because a tab icon has a much smaller size. Any common image format is
 * accepted (JPG, PNG, WebP, ICO), so the auxiliary can upload a plain image.
 */
public final class ClinicFavicon {

    /** A tab icon is read at 16–48 px, so it stays small (spec B, S2). */
    public static final int MAX_BYTES = 1024 * 1024;

    private final byte[] bytes;
    private final String contentType;

    private ClinicFavicon(byte[] bytes, String contentType) {
        this.bytes = bytes;
        this.contentType = contentType;
    }

    public static ClinicFavicon of(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new InvalidClinicFaviconException();
        }
        if (bytes.length > MAX_BYTES) {
            throw new ClinicFaviconTooLargeException();
        }
        return new ClinicFavicon(bytes.clone(), detectContentType(bytes));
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
        // ICO header: reserved 00 00, type 01 00.
        if (matches(bytes, 0, 0x00, 0x00, 0x01, 0x00)) {
            return "image/x-icon";
        }
        throw new InvalidClinicFaviconException();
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
