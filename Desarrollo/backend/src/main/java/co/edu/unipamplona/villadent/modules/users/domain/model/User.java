package co.edu.unipamplona.villadent.modules.users.domain.model;

import co.edu.unipamplona.villadent.modules.users.domain.error.InvalidUserDataException;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * Staff account. Never stores a raw password: only its BCrypt hash.
 *
 * <p>It carries the state of its email address: {@code emailVerifiedAt == null} means the
 * account was created while its clinic could deliver the confirmation link and its owner
 * has not opened it yet, so the account cannot sign in.
 */
public final class User {

    /**
     * Accounts verified by design (the bootstrap admin, the first auxiliary of a clinic
     * and the fixtures of rows that predate V22) have no real confirmation moment: the
     * migration stores {@code now()} for every row that exists, and the epoch is used for
     * the ones the application itself marks as already verified without knowing when. The
     * column only needs to be non-null to mean "verified".
     */
    private static final Instant UNKNOWN_VERIFICATION_MOMENT = Instant.EPOCH;

    private final Long id;
    private final String name;
    private final String email;
    private final String passwordHash;
    private final Role role;
    private final boolean active;
    private final Long clinicId;
    private final Instant emailVerifiedAt;

    public User(Long id, String name, String email, String passwordHash, Role role, boolean active) {
        this(id, name, email, passwordHash, role, active, null, UNKNOWN_VERIFICATION_MOMENT);
    }

    public User(
            Long id,
            String name,
            String email,
            String passwordHash,
            Role role,
            boolean active,
            Long clinicId) {
        this(id, name, email, passwordHash, role, active, clinicId, UNKNOWN_VERIFICATION_MOMENT);
    }

    public User(
            Long id,
            String name,
            String email,
            String passwordHash,
            Role role,
            boolean active,
            Long clinicId,
            Instant emailVerifiedAt) {
        this.id = id;
        this.name = requireName(name);
        this.email = normalizeEmail(email);
        this.passwordHash = requirePasswordHash(passwordHash);
        this.role = Objects.requireNonNull(role, "role is required");
        this.active = active;
        this.clinicId = clinicId;
        this.emailVerifiedAt = emailVerifiedAt;
    }

    /** An account born verified: the clinic has no mailbox that could prove the address. */
    public static User create(String name, String email, String passwordHash, Role role) {
        return new User(null, name, email, passwordHash, role, true, null, UNKNOWN_VERIFICATION_MOMENT);
    }

    public static User create(String name, String email, String passwordHash, Role role, Long clinicId) {
        return new User(null, name, email, passwordHash, role, true, clinicId, UNKNOWN_VERIFICATION_MOMENT);
    }

    /**
     * An account verified by design, with the moment stated by the caller. The bootstrap
     * and the provisioning of a clinic use it so the exemption is visible here and not as
     * a condition scattered over the use cases.
     */
    public static User createVerified(
            String name,
            String email,
            String passwordHash,
            Role role,
            Long clinicId,
            Instant verifiedAt) {
        return new User(null, name, email, passwordHash, role, true, clinicId,
                Objects.requireNonNull(verifiedAt, "verifiedAt is required"));
    }

    /** An account that must confirm its address before signing in. */
    public static User createPending(
            String name, String email, String passwordHash, Role role, Long clinicId) {
        return new User(null, name, email, passwordHash, role, true, clinicId, null);
    }

    public User changeActive(boolean active) {
        return new User(id, name, email, passwordHash, role, active, clinicId, emailVerifiedAt);
    }

    public User changeIdentity(String name, String email) {
        return new User(id, name, email, passwordHash, role, active, clinicId, emailVerifiedAt);
    }

    public User markEmailVerified(Instant verifiedAt) {
        return new User(id, name, email, passwordHash, role, active, clinicId,
                Objects.requireNonNull(verifiedAt, "verifiedAt is required"));
    }

    public static String normalizeEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new InvalidUserDataException("El correo del usuario no es válido.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidUserDataException("El nombre del usuario es obligatorio.");
        }
        return name.trim();
    }

    private static String requirePasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new InvalidUserDataException("La contraseña del usuario es obligatoria.");
        }
        return passwordHash;
    }

    public Long id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String email() {
        return email;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public Role role() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public Long clinicId() {
        return clinicId;
    }

    /** The moment the address was proven, or null while the account is still pending. */
    public Instant emailVerifiedAt() {
        return emailVerifiedAt;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }
}
