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
     * @return the account of the token when this call consumed it.
     */
    Optional<Long> consume(String tokenHash, Instant now);
}
