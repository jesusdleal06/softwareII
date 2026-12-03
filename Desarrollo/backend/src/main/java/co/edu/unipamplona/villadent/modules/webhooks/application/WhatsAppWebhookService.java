package co.edu.unipamplona.villadent.modules.webhooks.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.RecordWhatsAppAccountEventUseCase;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.InboundWhatsAppMessage;
import co.edu.unipamplona.villadent.modules.webhooks.domain.model.WhatsAppAccountEvent;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.ClinicPhoneNumberIndex;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.DeliveryStatusHandler;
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

    private static final System.Logger LOG = System.getLogger(WhatsAppWebhookService.class.getName());

    private final WebhookSignatureVerifier signatures;
    private final WhatsAppWebhookReader reader;
    private final ClinicPhoneNumberIndex clinics;
    private final WhatsAppInboundMessageReader messages;
    private final RecordWhatsAppAccountEventUseCase accountEvents;

    private final InboundMessageHandler handler;
    private final DeliveryStatusHandler deliveryStatuses;

    public WhatsAppWebhookService(
            WebhookSignatureVerifier signatures,
            WhatsAppWebhookReader reader,
            ClinicPhoneNumberIndex clinics,
            WhatsAppInboundMessageReader messages,
            RecordWhatsAppAccountEventUseCase accountEvents,
            InboundMessageHandler handler,
            DeliveryStatusHandler deliveryStatuses) {
        this.signatures = signatures;
        this.reader = reader;
        this.clinics = clinics;
        this.messages = messages;
        this.accountEvents = accountEvents;
        this.handler = handler;
        this.deliveryStatuses = deliveryStatuses;
    }

    public WebhookHandling receive(String signatureHeader, byte[] rawBody) {
        if (!signatures.isConfigured()) {
            return new WebhookHandling(WebhookResult.REJECTED_UNCONFIGURED, null, null);
        }
        byte[] body = rawBody == null ? new byte[0] : rawBody;
        if (!signatures.isValid(signatureHeader, body)) {
            return new WebhookHandling(WebhookResult.REJECTED_SIGNATURE, null, null);
        }

        boolean hasDeliveryStatuses = handleDeliveryStatuses(body);
        Optional<WhatsAppAccountEvent> accountEvent = reader.accountEvent(body);
        if (accountEvent.isPresent()) {
            WhatsAppAccountEvent event = accountEvent.get();
            Optional<Long> clinicId = accountEvents.record(event.wabaId(), event.event());
            return new WebhookHandling(WebhookResult.ACCEPTED, null, clinicId.orElse(null));
        }

        // A receipt-only batch has already been routed per change. Do not look
        // up its first clinic again through the inbound verification path.
        if (hasDeliveryStatuses && messages.textMessages(body).isEmpty()) {
            return new WebhookHandling(WebhookResult.ACCEPTED, null, null);
        }

        String phoneNumberId = reader.phoneNumberId(body).orElse(null);
        return clinics.clinicIdOf(phoneNumberId)
                .map(clinicId -> accepted(clinicId, phoneNumberId, body))
                .orElseGet(() -> new WebhookHandling(
                        WebhookResult.UNKNOWN_CLINIC, phoneNumberId, null));
    }

    private boolean handleDeliveryStatuses(byte[] body) {
        var receipts = reader.deliveryStatuses(body);
        for (var receipt : receipts) {
            try {
                var clinic = clinics.clinicIdOf(receipt.phoneNumberId());
                if (clinic.isPresent()) {
                    deliveryStatuses.handle(clinic.get(), receipt);
                } else {
                    LOG.log(System.Logger.Level.INFO, "Ignoring a WhatsApp status for an unknown clinic.");
                }
            } catch (RuntimeException failure) {
                logProcessingFailure(failure);
            }
        }
        return !receipts.isEmpty();
    }

    private static void logProcessingFailure(RuntimeException failure) {
        // A payload or exception message can contain patient data.
        LOG.log(System.Logger.Level.WARNING, "Could not process a verified WhatsApp delivery receipt ({0}).",
                failure.getClass().getSimpleName());
    }

    private WebhookHandling accepted(Long clinicId, String phoneNumberId, byte[] body) {
        for (InboundWhatsAppMessage message : messages.textMessages(body)) {
            handler.handle(clinicId, message);
        }
        return new WebhookHandling(WebhookResult.ACCEPTED, phoneNumberId, clinicId);
    }
}
