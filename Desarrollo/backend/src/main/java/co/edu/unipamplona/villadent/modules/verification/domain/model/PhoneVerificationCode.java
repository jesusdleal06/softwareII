package co.edu.unipamplona.villadent.modules.verification.domain.model;

import java.time.Instant;

/**
 * A one-time code requested to prove that a patient owns a phone number. The backend never sends
 * the code: the patient sends it from WhatsApp and the inbound handler matches it.
 * Only the SHA-256 hashes of the code and of the verification id are kept.
 */
public final class PhoneVerificationCode {

    public static final int MAX_ATTEMPTS = 3;
    public static final int VALIDITY_MINUTES = 10;

    private final Long id;
    private final String phone;
    private final String codeHash;
    private final String verificationIdHash;
    private final Instant expiresAt;
    private final int attempts;
    private final VerificationState state;
    private final boolean invalidated;
    private final String clientIp;
    private final Instant createdAt;

    public PhoneVerificationCode(
            Long id,
            String phone,
            String codeHash,
            String verificationIdHash,
            Instant expiresAt,
            int attempts,
            VerificationState state,
            boolean invalidated,
            String clientIp,
            Instant createdAt) {
        this.id = id;
        this.phone = phone;
        this.codeHash = codeHash;
        this.verificationIdHash = verificationIdHash;
        this.expiresAt = expiresAt;
        this.attempts = attempts;
        this.state = state;
        this.invalidated = invalidated;
        this.clientIp = clientIp;
        this.createdAt = createdAt;
    }

    public static PhoneVerificationCode issue(
            String phone,
            String codeHash,
            String verificationIdHash,
            Instant createdAt,
            Instant expiresAt,
            String clientIp) {
        return new PhoneVerificationCode(
                null,
                phone,
                codeHash,
                verificationIdHash,
                expiresAt,
                0,
                VerificationState.PENDING,
                false,
                clientIp,
                createdAt);
    }

    public PhoneVerificationCode registerWrongAttempt() {
        int nextAttempts = attempts + 1;
        return new PhoneVerificationCode(
                id,
                phone,
                codeHash,
                verificationIdHash,
                expiresAt,
                nextAttempts,
                state,
                invalidated || nextAttempts >= MAX_ATTEMPTS,
                clientIp,
                createdAt);
    }

    public PhoneVerificationCode invalidate() {
        return new PhoneVerificationCode(
                id, phone, codeHash, verificationIdHash, expiresAt, attempts, state, true, clientIp, createdAt);
    }

    public PhoneVerificationCode markVerified() {
        return new PhoneVerificationCode(
                id, phone, codeHash, verificationIdHash, expiresAt, attempts,
                VerificationState.VERIFIED, invalidated, clientIp, createdAt);
    }

    public PhoneVerificationCode markConsumed() {
        return new PhoneVerificationCode(
                id, phone, codeHash, verificationIdHash, expiresAt, attempts,
                VerificationState.CONSUMED, invalidated, clientIp, createdAt);
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isPending() {
        return state == VerificationState.PENDING;
    }

    public boolean isVerified() {
        return state == VerificationState.VERIFIED;
    }

    public boolean isConsumed() {
        return state == VerificationState.CONSUMED;
    }

    public boolean isUsable(Instant now) {
        return isPending() && !invalidated && !isExpired(now);
    }

    public boolean isExchangeable(Instant now) {
        return isVerified() && !invalidated && !isExpired(now);
    }

    public Long id() {
        return id;
    }

    public String phone() {
        return phone;
    }

    public String codeHash() {
        return codeHash;
    }

    public String verificationIdHash() {
        return verificationIdHash;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public int attempts() {
        return attempts;
    }

    public VerificationState state() {
        return state;
    }

    public boolean invalidated() {
        return invalidated;
    }

    public String clientIp() {
        return clientIp;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
