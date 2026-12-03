package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSender;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationUrlProvider;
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
 *
 * <p>Two bodies travel in one message: a plain-text one, for a client that renders no
 * HTML, and an HTML one with the button «Confirmar mi correo» plus the same link written
 * out, so the account can be confirmed even when the button does not work.
 */
public class SmtpEmailVerificationSender implements EmailVerificationSender {

    static final String SUBJECT = "Verifica tu correo";

    /** Neither the clinic nor the platform has a mailbox, so the link cannot leave. */
    static final String MISSING_MAILBOX =
            "La clínica no tiene un buzón de correo activo. Intenta de nuevo en unos minutos.";

    private final SmtpEmailClient client;
    private final EffectiveMailbox mailboxes;
    private final EmailVerificationUrlProvider confirmationUrls;

    public SmtpEmailVerificationSender(
            SmtpEmailClient client,
            EffectiveMailbox mailboxes,
            EmailVerificationUrlProvider confirmationUrls) {
        this.client = client;
        this.mailboxes = mailboxes;
        this.confirmationUrls = confirmationUrls;
    }

    @Override
    public void sendVerificationLink(User user, String rawToken) {
        EmailMailbox mailbox = mailboxes.forClinic(user.clinicId())
                .orElseThrow(() -> new EmailDeliveryException(MISSING_MAILBOX));
        String link = link(user.clinicId(), rawToken);
        client.send(
                mailbox, user.email(), SUBJECT, textBody(user, link), htmlBody(user, link));
    }

    /** The plain-text alternative: the same link, for a client that renders no HTML. */
    String textBody(User user, String link) {
        return """
                Hola %s:

                Para ingresar a tu clínica en Agendapro, confirma que este correo es tuyo:

                %s

                El enlace vence en %d horas y sirve una sola vez. Si no esperabas este mensaje, ignóralo."""
                .formatted(user.name(), link, EmailVerificationToken.VALIDITY.toHours());
    }

    /**
     * The HTML body: the confirmation as a button, and the same link written out below,
     * so the address can be confirmed even if the button fails. Inline styles only, since
     * the mail client drops a stylesheet of its own.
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
                                <p style="margin:0 0 24px;">Para ingresar a tu clínica en Agendapro, confirma que este correo es tuyo.</p>
                                <p style="margin:0 0 24px;text-align:center;">
                                  <a href="{{link}}" style="display:inline-block;background-color:#0f766e;color:#ffffff;text-decoration:none;font-weight:bold;font-size:16px;padding:14px 28px;border-radius:8px;">Confirmar mi correo</a>
                                </p>
                                <p style="margin:0 0 8px;font-size:13px;color:#71717a;">Si el botón no funciona, copia y pega este enlace en tu navegador:</p>
                                <p style="margin:0 0 24px;font-size:13px;word-break:break-all;"><a href="{{link}}" style="color:#0f766e;">{{link}}</a></p>
                                <p style="margin:0;font-size:13px;color:#71717a;">El enlace vence en {{hours}} horas y sirve una sola vez. Si no esperabas este mensaje, ignóralo.</p>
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
                .replace("{{hours}}", Long.toString(EmailVerificationToken.VALIDITY.toHours()));
    }

    private String link(Long clinicId, String rawToken) {
        String confirmationUrl = confirmationUrls.confirmationUrlFor(clinicId);
        String separator = confirmationUrl.contains("?") ? "&" : "?";
        return confirmationUrl + separator + "token=" + rawToken;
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
