package co.edu.unipamplona.villadent.shared.email;

import java.util.Optional;

/**
 * The mailbox of the platform account, the one the SaaS writes from when the clinic
 * that needs the mail has no mailbox of its own — the first auxiliary of a clinic
 * created from the administrator panel, for example, whose clinic does not exist yet.
 *
 * <p>It ships unconfigured: with no user or no application password there is no
 * platform mailbox, so callers keep the rule of "no mailbox, no mail". The values come
 * from {@code APP_EMAIL_PLATFORM_*} and the secret is never written to the repository
 * nor printed.
 */
public final class PlatformMailbox {

    private final EmailMailbox mailbox;

    private PlatformMailbox(EmailMailbox mailbox) {
        this.mailbox = mailbox;
    }

    /**
     * @return the configured mailbox, or an unconfigured one when the user or the
     *     application password is missing. A blank sender falls back to the user, so
     *     the message always has a From address.
     */
    public static PlatformMailbox from(
            String host, int port, String user, String password, String sender, String senderName) {
        if (isBlank(user) || isBlank(password)) {
            return new PlatformMailbox(null);
        }
        String address = isBlank(sender) ? user.trim() : sender.trim();
        String senderLabel = isBlank(senderName) ? null : senderName.trim();
        return new PlatformMailbox(
                new EmailMailbox(host, port, user.trim(), password, address, senderLabel));
    }

    /** The platform mailbox, only when a user and an application password are configured. */
    public Optional<EmailMailbox> mailbox() {
        return Optional.ofNullable(mailbox);
    }

    public boolean isConfigured() {
        return mailbox != null;
    }

    @Override
    public String toString() {
        return isConfigured() ? "PlatformMailbox[" + mailbox + "]" : "PlatformMailbox[unconfigured]";
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
