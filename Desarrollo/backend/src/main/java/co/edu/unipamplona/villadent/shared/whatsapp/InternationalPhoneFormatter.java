package co.edu.unipamplona.villadent.shared.whatsapp;

/**
 * Formats Colombian mobile numbers for the WhatsApp Cloud API, which expects
 * the country code prefixed to the local number.
 */
public final class InternationalPhoneFormatter {

    private static final String COUNTRY_CODE = "57";

    private InternationalPhoneFormatter() {
    }

    public static String toInternational(String phone) {
        if (phone == null) {
            return null;
        }
        if (phone.length() == COUNTRY_CODE.length() + 10 && phone.startsWith(COUNTRY_CODE)) {
            return phone;
        }
        return COUNTRY_CODE + phone;
    }

    /**
     * Inverse of {@link #toInternational(String)}: a WhatsApp wa_id becomes the national number only
     * when it carries the Colombian country code; any other country is ignored.
     */
    public static String toNational(String international) {
        if (international == null) {
            return null;
        }
        if (international.length() == COUNTRY_CODE.length() + 10
                && international.startsWith(COUNTRY_CODE)) {
            return international.substring(COUNTRY_CODE.length());
        }
        return null;
    }
}
