package co.edu.unipamplona.villadent.modules.webhooks.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.RecordWhatsAppAccountEventUseCase;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppDeliveryStatus;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.ClinicPhoneNumberIndex;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.DeliveryStatusHandler;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.InboundMessageHandler;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WebhookSignatureVerifier;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppInboundMessageReader;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppWebhookReader;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WhatsAppWebhookServiceTest {

    @Test
    @DisplayName("CP-RF05-10: acknowledges a signed batch even when one clinic lookup fails")
    void acknowledgesProcessingFailure() {
        byte[] body = {1};
        var signature = mock(WebhookSignatureVerifier.class);
        var reader = mock(WhatsAppWebhookReader.class);
        var clinics = mock(ClinicPhoneNumberIndex.class);
        var statuses = mock(DeliveryStatusHandler.class);
        var webhook = new WhatsAppWebhookService(signature, reader, clinics,
                mock(WhatsAppInboundMessageReader.class), mock(RecordWhatsAppAccountEventUseCase.class),
                mock(InboundMessageHandler.class), statuses);
        var failing = new WhatsAppDeliveryStatus("clinic-a", "wamid.a", "delivered", Instant.EPOCH, null, null);
        var working = new WhatsAppDeliveryStatus("clinic-b", "wamid.b", "delivered", Instant.EPOCH, null, null);
        when(signature.isConfigured()).thenReturn(true);
        when(signature.isValid("valid", body)).thenReturn(true);
        when(reader.phoneNumberId(body)).thenReturn(Optional.of("clinic-a"));
        when(reader.deliveryStatuses(body)).thenReturn(List.of(failing, working));
        when(clinics.clinicIdOf("clinic-a")).thenThrow(new IllegalStateException("Lookup unavailable"));
        when(clinics.clinicIdOf("clinic-b")).thenReturn(Optional.of(2L));

        assertThat(webhook.receive("valid", body).result()).isEqualTo(WebhookResult.ACCEPTED);
        verify(statuses).handle(2L, working);
    }
}
