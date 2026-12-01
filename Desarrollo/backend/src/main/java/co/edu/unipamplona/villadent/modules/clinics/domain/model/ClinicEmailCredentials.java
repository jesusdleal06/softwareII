package co.edu.unipamplona.villadent.modules.clinics.domain.model;

/**
 * The SMTP mailbox of one clinic with the application password already decrypted,
 * ready for the client that sends. The secret never leaves the backend.
 */
public record ClinicEmailCredentials(
        Long clinicId,
        String host,
        int port,
        String user,
        String secret,
        String sender,
        String senderName,
        boolean active) {

    public ClinicEmailCredentials {
        if (clinicId == null) {
            throw new IllegalArgumentException("El identificador de la clínica es obligatorio.");
        }
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("El servidor SMTP es obligatorio.");
        }
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("La contraseña de aplicación es obligatoria.");
        }
    }

    /**
     * Masks the application password: the record may end up in a log line or a
     * debugger view, and the decrypted secret must never be readable there.
     */
    @Override
    public String toString() {
        return "ClinicEmailCredentials[clinicId=" + clinicId
                + ", host=" + host
                + ", port=" + port
                + ", user=" + user
                + ", secret=***"
                + ", sender=" + sender
                + ", senderName=" + senderName
                + ", active=" + active
                + "]";
    }
}
