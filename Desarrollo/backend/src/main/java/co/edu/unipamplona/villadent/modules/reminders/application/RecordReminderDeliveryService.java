package co.edu.unipamplona.villadent.modules.reminders.application;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.RecordReminderDeliveryUseCase;
import java.time.Instant;
import org.springframework.transaction.annotation.Transactional;

public class RecordReminderDeliveryService implements RecordReminderDeliveryUseCase {

    private static final System.Logger LOG = System.getLogger(RecordReminderDeliveryService.class.getName());

    private final ReminderRepository reminders;

    public RecordReminderDeliveryService(ReminderRepository reminders) {
        this.reminders = reminders;
    }

    @Override
    @Transactional
    public void record(String messageId, Instant deliveredAt, String failure) {
        var found = reminders.findByWhatsAppMessageIdForUpdate(messageId);
        if (found.isEmpty()) {
            LOG.log(System.Logger.Level.INFO, "Ignoring a WhatsApp status without a matching reminder in this clinic.");
            return;
        }
        var previous = found.get();
        var updated = failure == null
                ? previous.delivered(deliveredAt)
                : previous.deliveryFailed(ReminderFailureRecorder.limitError(failure));
        if (updated != previous) {
            reminders.save(updated);
        }
    }
}
