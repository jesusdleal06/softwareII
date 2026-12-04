package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationSender;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationUrlProvider;
import co.edu.unipamplona.villadent.modules.users.infrastructure.clinics.EffectiveMailbox;
import co.edu.unipamplona.villadent.shared.email.BrandedEmail;
import co.edu.unipamplona.villadent.shared.email.EmailBrand;
import co.edu.unipamplona.villadent.shared.email.EmailDeliveryException;
import co.edu.unipamplona.villadent.shared.email.EmailMailbox;
import co.edu.unipamplona.villadent.shared.email.SmtpEmailClient;

/**
 * Sends the confirmation link through the effective mailbox of the clinic of the account:
 * the mailbox of the clinic when it is active, or the mailbox of the platform when the
 * clinic has none yet — the first auxiliary of a clinic created from the platform panel.
 *
 * <p>It is the {@code users} adapter of the {@code shared} mail client: the mailbox comes
 * from {@link EffectiveMailbox}, which owns the order of the choice, and the identity of
 * the message —logo, name and colors— from {@link ClinicEmailBrandResolver}: the clinic of
 * the account, or AgendaPro in black and white for the platform's own accounts.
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
    private final EmailBrands brands;

    public SmtpEmailVerificationSender(
            SmtpEmailClient client,
            EffectiveMailbox mailboxes,
            EmailVerificationUrlProvider confirmationUrls,
            EmailBrands brands) {
        this.client = client;
        this.mailboxes = mailboxes;
        this.confirmationUrls = confirmationUrls;
        this.brands = brands;
    }

    @Override
    public void sendVerificationLink(User user, String rawToken) {
        EmailMailbox mailbox = mailboxes.forClinic(user.clinicId())
                .orElseThrow(() -> new EmailDeliveryException(MISSING_MAILBOX));
        EmailBrand brand = brands.forUser(user);
        String link = link(user.clinicId(), rawToken);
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

                Para ingresar a tu clínica en AgendaPro, confirma que este correo es tuyo:

                %s

                El enlace vence en %d horas y sirve una sola vez. Si no esperabas este mensaje, ignóralo."""
                .formatted(user.name(), link, EmailVerificationToken.VALIDITY.toHours());
    }

    /**
     * The HTML body: the confirmation as a button, and the same link written out below,
     * so the address can be confirmed even if the button fails. The identity of the mail
     * —logo, name and colors— comes from {@link BrandedEmail}.
     */
    String htmlBody(EmailBrand brand, User user, String link) {
        String content = BrandedEmail.greeting(user.name())
                + BrandedEmail.paragraph(
                        "Para ingresar a tu clínica en AgendaPro, confirma que este correo es tuyo.")
                + BrandedEmail.button(brand, "Confirmar mi correo", link)
                + BrandedEmail.fallbackLink(brand, link)
                + BrandedEmail.note(brand, "El enlace vence en "
                        + EmailVerificationToken.VALIDITY.toHours()
                        + " horas y sirve una sola vez. Si no esperabas este mensaje, ignóralo.");
        return BrandedEmail.html(
                brand, "Confirma tu correo para ingresar a tu clínica en AgendaPro.", content);
    }

    private String link(Long clinicId, String rawToken) {
        String confirmationUrl = confirmationUrls.confirmationUrlFor(clinicId);
        String separator = confirmationUrl.contains("?") ? "&" : "?";
        return confirmationUrl + separator + "token=" + rawToken;
    }
}
