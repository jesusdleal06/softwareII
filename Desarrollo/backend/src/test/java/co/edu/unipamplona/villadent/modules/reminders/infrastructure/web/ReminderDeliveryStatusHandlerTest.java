package co.edu.unipamplona.villadent.modules.reminders.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.RecordReminderDeliveryUseCase;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppDeliveryStatus;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReminderDeliveryStatusHandlerTest {

    @Test
    @DisplayName("CP-RF05-10: no delivery time is invented for a receipt without a valid timestamp")
    void ignoresMissingDeliveryTime() {
        var useCase = mock(RecordReminderDeliveryUseCase.class);
        var handler = new ReminderDeliveryStatusHandler(useCase);

        handler.handle(1L, new WhatsAppDeliveryStatus("clinic", "wamid.test", "read", null, null, null));

        verifyNoInteractions(useCase);
    }

    @Test
    @DisplayName("CP-RF05-10: a failure without provider details is still recorded for the resolved clinic")
    void recordsFailuresWithoutProviderDetails() {
        var useCase = mock(RecordReminderDeliveryUseCase.class);
        var handler = new ReminderDeliveryStatusHandler(useCase);
        String expectedError = "No se pudo entregar el mensaje de WhatsApp.";
        doAnswer(call -> {
            assertThat(TenantContext.requireClinicId()).isEqualTo(2L);
            return null;
        }).when(useCase).record("wamid.test", null, expectedError);

        TenantContext.runWith(1L, () -> {
            handler.handle(2L, new WhatsAppDeliveryStatus("clinic", "wamid.test", "failed", null, null, null));
            assertThat(TenantContext.requireClinicId()).isEqualTo(1L);
        });
        verify(useCase).record("wamid.test", null, expectedError);
    }
}
