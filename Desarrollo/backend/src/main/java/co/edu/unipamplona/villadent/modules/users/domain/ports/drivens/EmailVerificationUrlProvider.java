package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

/**
 * The public page that confirms the email of a staff account, resolved for the clinic that
 * owns the account. The confirmation link must take the person to the site of that clinic,
 * never to a shared host that would show another clinic's brand.
 */
public interface EmailVerificationUrlProvider {

    /**
     * @param clinicId the clinic of the account, or null when the work has no clinic
     * @return the full URL of the confirmation page, without the token
     */
    String confirmationUrlFor(Long clinicId);
}
