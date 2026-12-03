package co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppDeliveryStatus;

public interface DeliveryStatusHandler {

    void handle(Long clinicId, WhatsAppDeliveryStatus receipt);
}
