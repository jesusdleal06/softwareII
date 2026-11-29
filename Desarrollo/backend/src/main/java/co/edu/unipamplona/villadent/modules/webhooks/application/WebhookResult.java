package co.edu.unipamplona.villadent.modules.webhooks.application;

/**
 * What happened with an incoming WhatsApp call. Only the two rejected outcomes
 * are errors; an unknown clinic is acknowledged on purpose.
 */
public enum WebhookResult {

    /** The event belongs to a clinic and was acknowledged. */
    ACCEPTED,

    /** The phone number id belongs to no clinic: 200, no effect (CP-RF14-11). */
    UNKNOWN_CLINIC,

    /** The signature does not match the raw body, or the header is missing. */
    REJECTED_SIGNATURE,

    /** The platform app secret is not configured, so no call can be trusted. */
    REJECTED_UNCONFIGURED
}
