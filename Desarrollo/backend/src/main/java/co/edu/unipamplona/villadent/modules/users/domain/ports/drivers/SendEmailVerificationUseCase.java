package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.users.domain.model.User;

/**
 * Sends the confirmation link of a new account. Called once, right after the account
 * was created, from the single place that decides whether it must verify its address.
 */
public interface SendEmailVerificationUseCase {

    /**
     * Issues a single use token with 24 hours of validity and delivers the link once the
     * transaction that created the account commits.
     */
    void sendTo(User user);
}
