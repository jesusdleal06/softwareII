package co.edu.unipamplona.villadent.modules.verification.application;

/**
 * Builds the patient-facing text of the WhatsApp verification message.
 */
public final class VerificationMessageBuilder {

    private VerificationMessageBuilder() {
    }

    public static String whatsAppText(String clinicShortName, String clinicName, String code) {
        String label = clinicShortName == null || clinicShortName.isBlank()
                ? clinicName
                : clinicShortName;
        return "Mi código de verificación de " + label + " es " + code;
    }
}
