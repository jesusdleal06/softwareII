package co.edu.unipamplona.villadent.shared.tenancy;

import java.util.Optional;

/**
 * Holds the clinic of the request being served (or of a background task that
 * explicitly selected one). It is always cleared in a finally block.
 */
public final class TenantContext {

    /** Clinic 1 is Villadent; background work must select its clinic explicitly. */
    public static final long DEFAULT_CLINIC_ID = 1L;

    /**
     * Discriminator used to fail closed when an HTTP request reaches Hibernate
     * without a resolved clinic. It never matches a real clinic, so tenant-scoped
     * queries return no rows instead of silently reading the default clinic.
     */
    public static final long NO_CLINIC_ID = Long.MIN_VALUE;

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<Optional<Long>> PREVIOUS = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> REQUEST = new ThreadLocal<>();
    private static final ThreadLocal<Long> LOGIN_FALLBACK = new ThreadLocal<>();

    private TenantContext() {
    }

    /**
     * Marks the current thread as serving an HTTP request until {@link #endRequest()}.
     * The clinic that was selected before the request is restored afterwards, so a
     * request never destroys the context of the work that triggered it.
     */
    public static void beginRequest() {
        PREVIOUS.set(currentClinicId());
        REQUEST.set(Boolean.TRUE);
        LOGIN_FALLBACK.remove();
    }

    public static void endRequest() {
        Optional<Long> previous = PREVIOUS.get();
        PREVIOUS.remove();
        REQUEST.remove();
        LOGIN_FALLBACK.remove();
        if (previous != null) {
            restore(previous);
        }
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
     * The clinic of the current work, or a failure when none was selected.
     *
     * <p>Returning a guessed clinic would write a row into the wrong tenant behind
     * the caller's back, so every caller, request or background task, must have
     * selected its clinic (seeders and the scheduler do it per clinic).
     */
    public static Long requireClinicId() {
        return currentClinicId()
                .orElseThrow(() -> new IllegalStateException("No hay una clínica en el contexto."));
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
        Optional<Long> previous = currentClinicId();
        set(clinicId);
        try {
            return action.get();
        } finally {
            restore(previous);
        }
    }

    public static void runWith(Long clinicId, Runnable action) {
        Optional<Long> previous = currentClinicId();
        set(clinicId);
        try {
            action.run();
        } finally {
            restore(previous);
        }
    }

    private static void restore(Optional<Long> previous) {
        if (previous.isPresent()) {
            set(previous.get());
        } else {
            clear();
        }
    }
}
