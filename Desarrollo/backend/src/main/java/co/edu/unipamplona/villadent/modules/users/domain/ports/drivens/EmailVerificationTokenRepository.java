package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import java.time.Instant;
import java.util.Optional;

public interface EmailVerificationTokenRepository {

    EmailVerificationToken save(EmailVerificationToken token);

    /**
     * Atomically marks the token as used when it exists, has not been used and has not
     * expired. Two confirmation requests with the same link therefore consume it once.
     *
     * <p>It runs over the platform pool: the confirmation link is opened with no clinic in
     * the request, so neither the tenant filter nor row level security can scope the lookup.
     * The token row itself records the clinic of the account, which this method returns.
     *
     * @return the account and clinic of the token when this call consumed it.
     */
    Optional<EmailVerificationToken.Reference> consume(String tokenHash, Instant now);
}
