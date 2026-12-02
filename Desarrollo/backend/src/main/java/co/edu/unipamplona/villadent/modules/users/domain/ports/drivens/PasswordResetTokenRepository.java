package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.users.domain.model.PasswordResetToken;
import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository {

    PasswordResetToken save(PasswordResetToken token);

    /**
     * Atomically marks the token as used when it exists, has not been used and has not
     * expired. It runs over the platform pool: the reset link is opened with no clinic
     * guaranteed in the request, so the token row itself names the clinic of the account.
     *
     * @return the account and clinic of the token when this call consumed it
     */
    Optional<PasswordResetToken.Reference> consume(String tokenHash, Instant now);

    /** How many links were issued for the account since {@code since}, for the mail limit. */
    long countCreatedSince(Long clinicId, Long userId, Instant since);

    /** Marks every still-unused link of the account as used before a new one is issued. */
    void invalidateActive(Long clinicId, Long userId, Instant now);
}
