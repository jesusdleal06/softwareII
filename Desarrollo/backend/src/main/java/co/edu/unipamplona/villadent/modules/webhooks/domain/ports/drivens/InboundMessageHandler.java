package co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.webhooks.domain.model.InboundWhatsAppMessage;

/**
 * A module that reacts to the text messages patients send to a clinic. The
 * implementation owns the tenant of the resolved clinic: the webhook itself only
 * knows the clinic id.
 */
public interface InboundMessageHandler {

    void handle(Long clinicId, InboundWhatsAppMessage message);
}
