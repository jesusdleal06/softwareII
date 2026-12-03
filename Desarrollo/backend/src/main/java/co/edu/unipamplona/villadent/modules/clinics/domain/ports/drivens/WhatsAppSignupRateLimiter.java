package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

/**
 * Per-user, per-clinic sliding window limits for the Embedded Signup flow.
 */
public interface WhatsAppSignupRateLimiter {

    boolean allowIntent(long clinicId, long userId);

    boolean allowCompletion(long clinicId, long userId);
}
