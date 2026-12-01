package co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.webhooks.domain.model.InboundWhatsAppMessage;
import java.util.List;

/**
 * Extracts the text messages of a verified webhook body. A body that is not the
 * JSON Meta documents carries no messages, so the event is acknowledged and ignored.
 */
public interface WhatsAppInboundMessageReader {

    List<InboundWhatsAppMessage> textMessages(byte[] rawBody);
}
