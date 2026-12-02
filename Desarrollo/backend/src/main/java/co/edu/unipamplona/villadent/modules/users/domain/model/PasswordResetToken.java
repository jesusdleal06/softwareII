package co.edu.unipamplona.villadent.modules.users.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A single use link that lets one staff account choose a new password. Only the SHA-256
 * hash of the token is kept here; the token itself only travels in the mail.
 */
public final class PasswordResetToken {

    /** A reset link lives one hour: enough to read the mail without leaving the door open. */
    public static final Duration VALIDITY = Duration.ofHours(1);

    private final Long id;
    private final Long userId;
    private final String tokenHash;
    private final Instant expiresAt;
    private final Instant usedAt;
    private final Instant createdAt;

    public PasswordResetToken(
            Long id,
            Long userId,
            String tokenHash,
            Instant expiresAt,
            Instant usedAt,
            Instant createdAt) {
        this.id = id;
        this.userId = Objects.requireNonNull(userId, "userId is required");
        this.tokenHash = requireHash(tokenHash);
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt is required");
        this.usedAt = usedAt;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    }

    /**
     * A fresh reset token for the account.
     *
     * @param tokenHash SHA-256 of the token that goes in the link
     * @param userId    account that the link lets choose a new password
     * @param issuedAt  moment the token was created, always from the injected clock
     */
    public static PasswordResetToken issue(String tokenHash, Long userId, Instant issuedAt) {
        Objects.requireNonNull(issuedAt, "issuedAt is required");
        return new PasswordResetToken(
                null, userId, tokenHash, issuedAt.plus(VALIDITY), null, issuedAt);
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    /**
     * The account a consumed reset link belongs to, together with the clinic that owns it.
     * The clinic is read back from the token row so the public reset request — which may
     * arrive with a different clinic in the context — can reach the account under its own
     * tenant.
     */
    public record Reference(Long userId, Long clinicId) {
        public Reference {
            Objects.requireNonNull(userId, "userId is required");
            Objects.requireNonNull(clinicId, "clinicId is required");
        }
    }

    private static String requireHash(String tokenHash) {
        if (tokenHash == null || tokenHash.isBlank()) {
            throw new IllegalArgumentException("El hash del token de restablecimiento es obligatorio.");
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

    public Instant createdAt() {
        return createdAt;
    }
}
