package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

import java.time.Instant;
import java.util.List;

/**
 * Reads and writes the second factor state of one account: the three TOTP columns of
 * {@code usuarios} and the recovery codes of {@code codigos_recuperacion_mfa}.
 *
 * <p>It is a port of its own, and not part of {@link UserRepository}, because its
 * operations must be atomic on their own: {@link #claimStep} is a conditional update in
 * the database, which is what makes a code single use even when two requests arrive at
 * the same time, and none of the copies can be lost by a use case that saves the
 * identity of the account afterwards.
 *
 * <p>Every method takes the clinic of the account, so a row level security policy of
 * {@code usuarios} and of the recovery codes table always filters it. A null clinic
 * means a platform account, which lives outside every clinic: those rows are written
 * and read through the platform pool, exactly like the platform user row itself.
 */
public interface MfaStore {

    /** Stores or replaces the encrypted secret and leaves the factor configured but inactive. */
    void stageSecret(Long clinicId, Long userId, byte[] encryptedSecret);

    /** Marks the factor as active from {@code activatedAt} on. */
    void activate(Long clinicId, Long userId, Instant activatedAt);

    /**
     * Records the step of a code that was just accepted, if and only if it is newer than
     * the last one accepted for the account.
     *
     * @return false when that step was already used: the code is a replay
     */
    boolean claimStep(Long clinicId, Long userId, long step);

    /**
     * Replaces the recovery codes of the account: the pending ones are marked as used
     * and the new hashes are appended, so a code of an earlier enrollment never works.
     */
    void saveRecoveryCodes(Long clinicId, Long userId, List<String> codeHashes, Instant issuedAt);

    /**
     * Consumes one pending recovery code.
     *
     * @return true only for the request that actually consumed it
     */
    boolean consumeRecoveryCode(Long clinicId, Long userId, String codeHash, Instant usedAt);

    /**
     * Removes the factor of the account: secret, activation, last step and any pending
     * recovery code. Nothing is deleted, the rows keep their history and the columns go
     * back to null.
     */
    void reset(Long clinicId, Long userId);
}
