package co.edu.unipamplona.villadent.modules.reminders.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RecordReminderDeliveryServiceTest {

    @Test
    @DisplayName("CP-RF05-10: unknown WhatsApp ids are ignored without saving")
    void ignoresUnknownId() {
        var reminders = mock(ReminderRepository.class);
        when(reminders.findByWhatsAppMessageIdForUpdate("wamid.unknown")).thenReturn(Optional.empty());

        new RecordReminderDeliveryService(reminders).record("wamid.unknown", null, "131026: Message undeliverable");

        verify(reminders).findByWhatsAppMessageIdForUpdate("wamid.unknown");
        verifyNoMoreInteractions(reminders);
    }
}
