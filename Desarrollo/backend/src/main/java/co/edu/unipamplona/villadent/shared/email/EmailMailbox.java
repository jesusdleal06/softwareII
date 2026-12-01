package co.edu.unipamplona.villadent.shared.email;

/**
 * One SMTP mailbox with the application password already decrypted, ready for the
 * client that sends.
 *
 * <p>It is the only mailbox type {@code shared} knows: the clinic credentials and the
 * mailbox of the platform are converted into it by the module that owns them, so this
 * package never imports a module and stays usable by either. The password never leaves
 * the backend and is never printed.
 */
public record EmailMailbox(
        String host,
        int port,
        String user,
        String password,
        String sender,
        String senderName) {

    public EmailMailbox {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("El servidor SMTP es obligatorio.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("La contraseña de aplicación es obligatoria.");
        }
    }

    /** The address the message leaves from: the sender, or the user when none is set. */
    public String from() {
        return sender == null || sender.isBlank() ? user : sender;
    }

    /**
     * Masks the application password: the record may end up in a log line or a
     * debugger view, and the decrypted secret must never be readable there.
     */
    @Override
    public String toString() {
        return "EmailMailbox[host=" + host
                + ", port=" + port
                + ", user=" + user
                + ", password=***"
                + ", sender=" + sender
                + ", senderName=" + senderName
                + "]";
    }
}
