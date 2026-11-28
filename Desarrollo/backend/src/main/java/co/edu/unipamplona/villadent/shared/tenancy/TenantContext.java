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

    private TenantContext() {
    }

    /** Marks the current thread as serving an HTTP request until {@link #endRequest()}. */
    public static void beginRequest() {
        REQUEST.set(Boolean.TRUE);
    }

    public static void endRequest() {
        REQUEST.remove();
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

    public static Long requireClinicId() {
        return currentClinicId()
                .orElseThrow(() -> new IllegalStateException("No hay una clínica en el contexto de la petición."));
    }

    public static void clear() {
        CURRENT.remove();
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
