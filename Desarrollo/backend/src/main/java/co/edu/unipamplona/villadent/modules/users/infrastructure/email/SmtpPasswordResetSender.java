package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import co.edu.unipamplona.villadent.modules.users.domain.model.PasswordResetToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordResetSender;
import co.edu.unipamplona.villadent.modules.users.infrastructure.clinics.EffectiveMailbox;
import co.edu.unipamplona.villadent.shared.email.BrandedEmail;
import co.edu.unipamplona.villadent.shared.email.EmailBrand;
import co.edu.unipamplona.villadent.shared.email.EmailDeliveryException;
import co.edu.unipamplona.villadent.shared.email.EmailMailbox;
import co.edu.unipamplona.villadent.shared.email.SmtpEmailClient;

/**
 * Sends the reset link through the effective mailbox of the clinic of the account, exactly
 * like the verification mail: the mailbox of the clinic when it is active, or the mailbox
 * of the platform when the clinic has none. The identity of the message —logo, name and
 * colors— comes from {@link ClinicEmailBrandResolver}: the clinic of the account, or
 * AgendaPro in black and white for the platform administrator.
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
    private final EmailBrands brands;

    public SmtpPasswordResetSender(
            SmtpEmailClient client,
            EffectiveMailbox mailboxes,
            String resetUrl,
            EmailBrands brands) {
        this.client = client;
        this.mailboxes = mailboxes;
        this.resetUrl = resetUrl;
        this.brands = brands;
    }

    @Override
    public void sendResetLink(User user, String rawToken) {
        EmailMailbox mailbox = mailboxes.forClinic(user.clinicId())
                .orElseThrow(() -> new EmailDeliveryException(MISSING_MAILBOX));
        EmailBrand brand = brands.forUser(user);
        String link = link(rawToken);
        client.send(
                mailbox,
                user.email(),
                SUBJECT,
                textBody(user, link),
                htmlBody(brand, user, link),
                brand.inlineImages());
    }

    /** The plain-text alternative: the same link, for a client that renders no HTML. */
    String textBody(User user, String link) {
        return """
                Hola %s:

                Para elegir una contraseña nueva en AgendaPro, abre este enlace:

                %s

                El enlace vence en %d hora y sirve una sola vez. Si no esperabas este mensaje, ignóralo."""
                .formatted(user.name(), link, PasswordResetToken.VALIDITY.toHours());
    }

    /**
     * The HTML body: the reset as a button, and the same link written out below. The
     * identity of the mail —logo, name and colors— comes from {@link BrandedEmail}.
     */
    String htmlBody(EmailBrand brand, User user, String link) {
        String content = BrandedEmail.greeting(user.name())
                + BrandedEmail.paragraph(
                        "Para elegir una contraseña nueva en AgendaPro, abre este enlace.")
                + BrandedEmail.button(brand, "Restablecer mi contraseña", link)
                + BrandedEmail.fallbackLink(brand, link)
                + BrandedEmail.note(brand, "El enlace vence en "
                        + PasswordResetToken.VALIDITY.toHours()
                        + " hora y sirve una sola vez. Si no esperabas este mensaje, ignóralo.");
        return BrandedEmail.html(
                brand, "Elige una contraseña nueva para tu cuenta de AgendaPro.", content);
    }

    private String link(String rawToken) {
        String separator = resetUrl.contains("?") ? "&" : "?";
        return resetUrl + separator + "token=" + rawToken;
    }
}
