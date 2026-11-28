package co.edu.unipamplona.villadent.shared.tenancy;

import java.util.Optional;

/**
 * Holds the clinic of the request being served (or of a background task that
 * explicitly selected one). It is always cleared in a finally block.
 */
public final class TenantContext {

    /**
     * Clinic used by background work and by non-request work until the scheduler
     * becomes per-clinic (TODO(A10)).
     */
    public static final long DEFAULT_CLINIC_ID = 1L;

    /**
     * Discriminator used to fail closed when an HTTP request reaches Hibernate
     * without a resolved clinic. It never matches a real clinic, so tenant-scoped
     * queries return no rows instead of silently reading the default clinic.
     */
    public static final long NO_CLINIC_ID = Long.MIN_VALUE;

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REQUEST = new ThreadLocal<>();
    private static final ThreadLocal<Long> LOGIN_FALLBACK = new ThreadLocal<>();

    private TenantContext() {
    }

    /** Marks the current thread as serving an HTTP request until {@link #endRequest()}. */
    public static void beginRequest() {
        REQUEST.set(Boolean.TRUE);
        LOGIN_FALLBACK.remove();
    }

    public static void endRequest() {
        REQUEST.remove();
        LOGIN_FALLBACK.remove();
    }

    /** True only while {@code TenantResolutionFilter} is processing an HTTP request. */
    public static boolean isRequestScoped() {
        return Boolean.TRUE.equals(REQUEST.get());
    }

    public static void set(Long clinicId) {
        if (clinicId == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(clinicId);
        }
    }

    public static Optional<Long> currentClinicId() {
        return Optional.ofNullable(CURRENT.get());
    }

    /**
     * The clinic of the current work, or a failure when an HTTP request has none.
     *
     * <p>Inside a request it must come from {@link #currentClinicId()}: returning a
     * guessed clinic would write a row into the wrong tenant behind the caller's
     * back, so a request without a clinic fails closed. Background work (seeders,
     * bootstrap, the reminder scheduler until A10) keeps the default clinic, the
     * same one {@link TenantIdentifierResolver} and {@link TenantAwareJpaTransactionManager}
     * use when there is no request.
     */
    public static Long requireClinicId() {
        Optional<Long> current = currentClinicId();
        if (current.isPresent()) {
            return current.get();
        }
        if (isRequestScoped()) {
            throw new IllegalStateException("No hay una clínica en el contexto de la petición.");
        }
        return DEFAULT_CLINIC_ID;
    }

    public static void clear() {
        CURRENT.remove();
        LOGIN_FALLBACK.remove();
    }

    /**
     * Login on a Host that is neither a clinic host nor the platform host (local
     * development) resolves the default clinic and marks it here. The login then
     * tries that clinic first and still accepts a platform account, so both a
     * clinic user and the platform admin can sign in on localhost.
     */
    public static void setLoginFallbackClinicId(Long clinicId) {
        if (clinicId == null) {
            LOGIN_FALLBACK.remove();
        } else {
            LOGIN_FALLBACK.set(clinicId);
        }
    }

    public static Optional<Long> loginFallbackClinicId() {
        return Optional.ofNullable(LOGIN_FALLBACK.get());
    }

    public static <T> T callWith(Long clinicId, java.util.function.Supplier<T> action) {
        set(clinicId);
        try {
            return action.get();
        } finally {
            clear();
        }
    }

    public static void runWith(Long clinicId, Runnable action) {
        set(clinicId);
        try {
            action.run();
        } finally {
            clear();
        }
    }
}
