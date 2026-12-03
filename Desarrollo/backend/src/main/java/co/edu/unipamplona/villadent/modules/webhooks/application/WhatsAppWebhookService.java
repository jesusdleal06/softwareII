package co.edu.unipamplona.villadent.modules.webhooks.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.RecordWhatsAppAccountEventUseCase;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.InboundWhatsAppMessage;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppAccountEvent;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.ClinicPhoneNumberIndex;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.InboundMessageHandler;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WebhookSignatureVerifier;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppInboundMessageReader;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppWebhookReader;

import java.util.Optional;

/**
 * Verifies the signature first, then routes an account level event by WABA id or
 * a patient message by phone number id. An unknown target is acknowledged as a
 * no-op, never as an error.
 */
public final class WhatsAppWebhookService {

    private final WebhookSignatureVerifier signatures;
    private final WhatsAppWebhookReader reader;
    private final ClinicPhoneNumberIndex clinics;
    private final WhatsAppInboundMessageReader messages;
    private final RecordWhatsAppAccountEventUseCase accountEvents;
    private final InboundMessageHandler handler;

    public WhatsAppWebhookService(
            WebhookSignatureVerifier signatures,
            WhatsAppWebhookReader reader,
            ClinicPhoneNumberIndex clinics,
            WhatsAppInboundMessageReader messages,
            RecordWhatsAppAccountEventUseCase accountEvents,
            InboundMessageHandler handler) {
        this.signatures = signatures;
        this.reader = reader;
        this.clinics = clinics;
        this.messages = messages;
        this.accountEvents = accountEvents;
        this.handler = handler;
    }

    public WebhookHandling receive(String signatureHeader, byte[] rawBody) {
        if (!signatures.isConfigured()) {
            return new WebhookHandling(WebhookResult.REJECTED_UNCONFIGURED, null, null);
        }
        byte[] body = rawBody == null ? new byte[0] : rawBody;
        if (!signatures.isValid(signatureHeader, body)) {
            return new WebhookHandling(WebhookResult.REJECTED_SIGNATURE, null, null);
        }

        Optional<WhatsAppAccountEvent> accountEvent = reader.accountEvent(body);
        if (accountEvent.isPresent()) {
            WhatsAppAccountEvent event = accountEvent.get();
            Optional<Long> clinicId = accountEvents.record(event.wabaId(), event.event());
            return new WebhookHandling(WebhookResult.ACCEPTED, null, clinicId.orElse(null));
        }

        String phoneNumberId = reader.phoneNumberId(body).orElse(null);
        return clinics.clinicIdOf(phoneNumberId)
                .map(clinicId -> accepted(clinicId, phoneNumberId, body))
                .orElseGet(() -> new WebhookHandling(
                        WebhookResult.UNKNOWN_CLINIC, phoneNumberId, null));
    }

    private WebhookHandling accepted(Long clinicId, String phoneNumberId, byte[] body) {
        for (InboundWhatsAppMessage message : messages.textMessages(body)) {
            handler.handle(clinicId, message);
        }
        return new WebhookHandling(WebhookResult.ACCEPTED, phoneNumberId, clinicId);
    }
}
