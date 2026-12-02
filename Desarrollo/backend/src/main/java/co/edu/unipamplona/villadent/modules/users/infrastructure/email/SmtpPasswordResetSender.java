package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import co.edu.unipamplona.villadent.modules.users.domain.model.PasswordResetToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetSender;
import co.edu.unipamplona.villadent.modules.users.infrastructure.clinics.EffectiveMailbox;
import co.edu.unipamplona.villadent.shared.email.EmailDeliveryException;
import co.edu.unipamplona.villadent.shared.email.EmailMailbox;
import co.edu.unipamplona.villadent.shared.email.SmtpEmailClient;

/**
 * Sends the reset link through the effective mailbox of the clinic of the account, exactly
 * like the verification mail: the mailbox of the clinic when it is active, or the mailbox
 * of the platform when the clinic has none.
 *
 * <p>Two bodies travel in one message: a plain-text one and an HTML one with the button
 * «Restablecer mi contraseña» plus the same link written out.
 */
public class SmtpPasswordResetSender implements PasswordResetSender {

    static final String SUBJECT = "Restablece tu contraseña";

    /** Neither the clinic nor the platform has a mailbox, so the link cannot leave. */
    static final String MISSING_MAILBOX =
            "La clínica no tiene un buzón de correo activo. Intenta de nuevo en unos minutos.";

    private final SmtpEmailClient client;
    private final EffectiveMailbox mailboxes;
    private final String resetUrl;

    public SmtpPasswordResetSender(
            SmtpEmailClient client, EffectiveMailbox mailboxes, String resetUrl) {
        this.client = client;
        this.mailboxes = mailboxes;
        this.resetUrl = resetUrl;
    }

    @Override
    public void sendResetLink(User user, String rawToken) {
        EmailMailbox mailbox = mailboxes.forClinic(user.clinicId())
                .orElseThrow(() -> new EmailDeliveryException(MISSING_MAILBOX));
        String link = link(rawToken);
        client.send(
                mailbox, user.email(), SUBJECT, textBody(user, link), htmlBody(user, link));
    }

    /** The plain-text alternative: the same link, for a client that renders no HTML. */
    String textBody(User user, String link) {
        return """
                Hola %s:

                Para elegir una contraseña nueva en Agendapro, abre este enlace:

                %s

                El enlace vence en %d hora y sirve una sola vez. Si no esperabas este mensaje, ignóralo."""
                .formatted(user.name(), link, PasswordResetToken.VALIDITY.toHours());
    }

    /**
     * The HTML body: the reset as a button, and the same link written out below. Inline
     * styles only, since the mail client drops a stylesheet of its own.
     */
    String htmlBody(User user, String link) {
        return """
                <!doctype html>
                <html lang="es">
                  <body style="margin:0;padding:0;background-color:#f4f4f5;">
                    <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background-color:#f4f4f5;padding:24px 0;">
                      <tr>
                        <td align="center">
                          <table role="presentation" cellpadding="0" cellspacing="0" style="width:100%;max-width:560px;background-color:#ffffff;border-radius:12px;">
                            <tr>
                              <td style="padding:32px;font-family:Arial,Helvetica,sans-serif;font-size:16px;line-height:1.5;color:#18181b;">
                                <p style="margin:0 0 16px;">Hola {{name}}:</p>
                                <p style="margin:0 0 24px;">Para elegir una contraseña nueva en Agendapro, abre este enlace.</p>
                                <p style="margin:0 0 24px;text-align:center;">
                                  <a href="{{link}}" style="display:inline-block;background-color:#0f766e;color:#ffffff;text-decoration:none;font-weight:bold;font-size:16px;padding:14px 28px;border-radius:8px;">Restablecer mi contraseña</a>
                                </p>
                                <p style="margin:0 0 8px;font-size:13px;color:#71717a;">Si el botón no funciona, copia y pega este enlace en tu navegador:</p>
                                <p style="margin:0 0 24px;font-size:13px;word-break:break-all;"><a href="{{link}}" style="color:#0f766e;">{{link}}</a></p>
                                <p style="margin:0;font-size:13px;color:#71717a;">El enlace vence en {{hours}} hora y sirve una sola vez. Si no esperabas este mensaje, ignóralo.</p>
                              </td>
                            </tr>
                          </table>
                        </td>
                      </tr>
                    </table>
                  </body>
                </html>
                """
                .replace("{{name}}", escapeHtml(user.name()))
                .replace("{{link}}", escapeHtml(link))
                .replace("{{hours}}", Long.toString(PasswordResetToken.VALIDITY.toHours()));
    }

    private String link(String rawToken) {
        String separator = resetUrl.contains("?") ? "&" : "?";
        return resetUrl + separator + "token=" + rawToken;
    }

    /** HTML-safe text: the name is typed by an operator and must not inject markup. */
    private static String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
