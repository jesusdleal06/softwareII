package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.shared.email.EmailBrand;

/**
 * The identity a mail of this account wears. It is the seam between the senders and the
 * clinic data: a test hands one brand, and the application resolves it from the clinic of
 * the account ({@link ClinicEmailBrandResolver}).
 */
@FunctionalInterface
public interface EmailBrands {

    EmailBrand forUser(User user);
}
