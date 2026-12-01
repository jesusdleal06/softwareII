package co.edu.unipamplona.villadent.modules.webhooks.domain.model;

/**
 * A text message a patient sent to the clinic's WhatsApp number. The webhook only
 * carries the sender and the body: everything else in the Meta payload is ignored.
 */
public record InboundWhatsAppMessage(String from, String text) {
}
