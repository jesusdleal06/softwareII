package co.edu.unipamplona.villadent.modules.webhooks.application;

/**
 * Outcome of one webhook call, with the data the caller needs to log it: the
 * phone number id that routed the event and the clinic that owns it.
 */
public record WebhookHandling(WebhookResult result, String phoneNumberId, Long clinicId) {
}
