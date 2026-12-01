package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSender;
import co.edu.unipamplona.villadent.modules.users.infrastructure.clinics.EffectiveMailbox;
import co.edu.unipamplona.villadent.shared.email.EmailDeliveryException;
import co.edu.unipamplona.villadent.shared.email.EmailMailbox;
import co.edu.unipamplona.villadent.shared.email.SmtpEmailClient;

/**
 * Sends the confirmation link through the effective mailbox of the clinic of the account:
 * the mailbox of the clinic when it is active, or the mailbox of the platform when the
 * clinic has none yet — the first auxiliary of a clinic created from the platform panel.
 *
 * <p>It is the {@code users} adapter of the {@code shared} mail client: the mailbox comes
 * from {@link EffectiveMailbox}, which owns the order of the choice, and the message is
 * written here, in Spanish, exactly like every other user-facing text of the project.
 */
public class SmtpEmailVerificationSender implements EmailVerificationSender {

    static final String SUBJECT = "Verifica tu correo";

    /** Neither the clinic nor the platform has a mailbox, so the link cannot leave. */
    static final String MISSING_MAILBOX =
            "La clínica no tiene un buzón de correo activo. Intenta de nuevo en unos minutos.";

    private final SmtpEmailClient client;
    private final EffectiveMailbox mailboxes;
    private final String confirmationUrl;

    public SmtpEmailVerificationSender(
            SmtpEmailClient client, EffectiveMailbox mailboxes, String confirmationUrl) {
        this.client = client;
        this.mailboxes = mailboxes;
        this.confirmationUrl = confirmationUrl;
    }

    @Override
    public void sendVerificationLink(User user, String rawToken) {
        EmailMailbox mailbox = mailboxes.forClinic(user.clinicId())
                .orElseThrow(() -> new EmailDeliveryException(MISSING_MAILBOX));
        client.send(mailbox, user.email(), SUBJECT, body(user, rawToken));
    }

    String body(User user, String rawToken) {
        return """
                Hola %s:

                Para ingresar a tu clínica en Agendapro, confirma que este correo es tuyo:

                %s

                El enlace vence en %d horas y sirve una sola vez. Si no esperabas este mensaje, ignóralo."""
                .formatted(user.name(), link(rawToken), EmailVerificationToken.VALIDITY.toHours());
    }

    private String link(String rawToken) {
        String separator = confirmationUrl.contains("?") ? "&" : "?";
        return confirmationUrl + separator + "token=" + rawToken;
    }
}
