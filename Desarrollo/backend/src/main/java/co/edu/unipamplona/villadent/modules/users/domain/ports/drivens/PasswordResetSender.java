package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.users.domain.model.User;

/** Delivers the one-use reset link to the address of the account. */
public interface PasswordResetSender {

    void sendResetLink(User user, String rawToken);
}
