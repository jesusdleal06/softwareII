package co.edu.unipamplona.villadent.modules.reminders.infrastructure.web;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.RecordReminderDeliveryUseCase;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppDeliveryStatus;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.DeliveryStatusHandler;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.springframework.stereotype.Component;

@Component
public class ReminderDeliveryStatusHandler implements DeliveryStatusHandler {

    private final RecordReminderDeliveryUseCase delivery;

    public ReminderDeliveryStatusHandler(RecordReminderDeliveryUseCase delivery) {
        this.delivery = delivery;
    }

    @Override
    public void handle(Long clinicId, WhatsAppDeliveryStatus receipt) {
        switch (receipt.status()) {
            case "delivered", "read" -> {
                if (receipt.timestamp() != null) {
                    TenantContext.runWith(clinicId,
                            () -> delivery.record(receipt.messageId(), receipt.timestamp(), null));
                }
            }
            case "failed" -> TenantContext.runWith(clinicId,
                    () -> delivery.record(receipt.messageId(), null, errorOf(receipt)));
            default -> {
                // "sent" is already recorded at send time.
            }
        }
    }

    private static String errorOf(WhatsAppDeliveryStatus receipt) {
        String title = receipt.errorTitle();
        if (title == null || title.isBlank()) {
            title = "No se pudo entregar el mensaje de WhatsApp.";
        }
        return receipt.errorCode() == null ? title : receipt.errorCode() + ": " + title;
    }
}
