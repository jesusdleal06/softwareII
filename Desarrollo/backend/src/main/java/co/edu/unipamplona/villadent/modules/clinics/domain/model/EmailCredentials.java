package co.edu.unipamplona.villadent.modules.clinics.domain.model;

/**
 * The SMTP mailbox of one clinic as it is stored: the application password arrives
 * here already encrypted, so nothing that holds this record can read it.
 */
public record EmailCredentials(
        String host,
        int port,
        String user,
        byte[] encryptedSecret,
        String sender,
        String senderName,
        boolean active) {

    public EmailCredentials {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("El servidor SMTP es obligatorio.");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("El puerto SMTP debe estar entre 1 y 65535.");
        }
        if (user == null || user.isBlank()) {
            throw new IllegalArgumentException("El usuario SMTP es obligatorio.");
        }
        if (encryptedSecret == null) {
            throw new IllegalArgumentException("La contraseña de aplicación es obligatoria.");
        }
        if (sender == null || sender.isBlank()) {
            throw new IllegalArgumentException("El remitente es obligatorio.");
        }
    }
}
