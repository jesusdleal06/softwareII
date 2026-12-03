package co.edu.unipamplona.villadent.modules.webhooks.domain.model;

/**
 * Account-level event received in a WhatsApp webhook: the WABA identifier from
 * the entry and the event name from the change value.
 */
public record WhatsAppAccountEvent(String wabaId, String event) {

    public WhatsAppAccountEvent {
        if (wabaId == null || wabaId.isBlank()) {
            throw new IllegalArgumentException("El identificador de la cuenta de WhatsApp es obligatorio.");
        }
        if (event == null || event.isBlank()) {
            throw new IllegalArgumentException("El evento de la cuenta de WhatsApp es obligatorio.");
        }
    }
}
