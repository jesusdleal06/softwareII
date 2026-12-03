package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import java.time.Instant;

/** Safe view of the WhatsApp connection returned by the API. Never contains token or PIN. */
public record WhatsAppConnectionStatus(
        boolean connected,
        String origin,
        String state,
        String wabaId,
        String phoneNumberId,
        String businessNumber,
        String reminderTemplate,
        String confirmationTemplate,
        String verificationTemplate,
        String templateLanguage,
        Instant connectedAt
) {

    public static WhatsAppConnectionStatus none() {
        return new WhatsAppConnectionStatus(false, null, "sin_conexion", null, null, null,
                null, null, null, null, null);
    }

    public static WhatsAppConnectionStatus from(WhatsAppSignupConnection connection) {
        boolean connected = connection.origin() != null && !"desconectado".equals(connection.state());
        return new WhatsAppConnectionStatus(
                connected,
                connection.origin(),
                connection.state(),
                connection.wabaId(),
                connection.phoneNumberId(),
                blankToNull(connection.businessNumber()),
                blankToNull(connection.reminderTemplate()),
                blankToNull(connection.confirmationTemplate()),
                blankToNull(connection.verificationTemplate()),
                blankToNull(connection.templateLanguage()),
                connection.connectedAt());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
