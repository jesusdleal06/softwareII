package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.users.domain.model.User;

/**
 * Delivers the confirmation link of one account.
 *
 * <p>It is called after the transaction that created the account (and the token) has
 * committed, so a mailbox that refuses the send leaves the account pending instead of
 * erasing it, and the caller still sees the delivery error.
 */
public interface EmailVerificationSender {

    void sendVerificationLink(User user, String rawToken);
}
