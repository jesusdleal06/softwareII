package co.edu.unipamplona.villadent.modules.users.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A single use link that proves the email address of one staff account. Only the
 * SHA-256 hash of the token is kept here, exactly like the patient phone token of the
 * verification module; the token itself only travels in the mail.
 */
public final class EmailVerificationToken {

    /** A confirmation link lives one day: long enough for the mail to be read. */
    public static final Duration VALIDITY = Duration.ofHours(24);

    private final Long id;
    private final Long userId;
    private final String tokenHash;
    private final Instant expiresAt;
    private final Instant usedAt;
    private final Long createdBy;
    private final Instant createdAt;

    public EmailVerificationToken(
            Long id,
            Long userId,
            String tokenHash,
            Instant expiresAt,
            Instant usedAt,
            Long createdBy,
            Instant createdAt) {
        this.id = id;
        this.userId = Objects.requireNonNull(userId, "userId is required");
        this.tokenHash = requireHash(tokenHash);
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt is required");
        this.usedAt = usedAt;
        this.createdBy = createdBy;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    }

    /**
     * A fresh token for the account.
     *
     * @param tokenHash  SHA-256 of the token that goes in the link
     * @param userId     account that the link verifies
     * @param createdBy  staff member that asked for the send; null on the automatic one
     * @param issuedAt   moment the token was created, always from the injected clock
     */
    public static EmailVerificationToken issue(
            String tokenHash, Long userId, Long createdBy, Instant issuedAt) {
        Objects.requireNonNull(issuedAt, "issuedAt is required");
        return new EmailVerificationToken(
                null, userId, tokenHash, issuedAt.plus(VALIDITY), null, createdBy, issuedAt);
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    /**
     * The account a consumed confirmation link proves, together with the clinic that owns
     * it. The clinic is read back from the token row so the public verify request — which
     * arrives with no clinic in the context — can resolve the account under its own tenant.
     */
    public record Reference(Long userId, Long clinicId) {
        public Reference {
            Objects.requireNonNull(userId, "userId is required");
            Objects.requireNonNull(clinicId, "clinicId is required");
        }
    }

    private static String requireHash(String tokenHash) {
        if (tokenHash == null || tokenHash.isBlank()) {
            throw new IllegalArgumentException("El hash del token de verificación es obligatorio.");
        }
        return tokenHash;
    }

    public Long id() {
        return id;
    }

    public Long userId() {
        return userId;
    }

    public String tokenHash() {
        return tokenHash;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Instant usedAt() {
        return usedAt;
    }

    public Long createdBy() {
        return createdBy;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
