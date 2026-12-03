package co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers;

import java.time.Instant;

public interface RecordReminderDeliveryUseCase {

    void record(String messageId, Instant deliveredAt, String failure);
}
