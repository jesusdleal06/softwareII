package co.edu.unipamplona.villadent.modules.webhooks.application;

import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.ClinicPhoneNumberIndex;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WebhookSignatureVerifier;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppWebhookReader;

/**
 * Receives a WhatsApp event: verifies the signature against the raw body,
 * resolves the clinic that owns {@code metadata.phone_number_id} and reports the
 * outcome. It never writes anything: this task only acknowledges events.
 *
 * <p>Order matters. The clinic is looked up only after the signature verified,
 * so an unsigned call can never probe which phone number ids exist.
 */
public class WhatsAppWebhookService {

    private final WebhookSignatureVerifier signatures;
    private final WhatsAppWebhookReader reader;
    private final ClinicPhoneNumberIndex clinics;

    public WhatsAppWebhookService(
            WebhookSignatureVerifier signatures,
            WhatsAppWebhookReader reader,
            ClinicPhoneNumberIndex clinics) {
        this.signatures = signatures;
        this.reader = reader;
        this.clinics = clinics;
    }

    public WebhookHandling receive(String signatureHeader, byte[] rawBody) {
        if (!signatures.isConfigured()) {
            return new WebhookHandling(WebhookResult.REJECTED_UNCONFIGURED, null, null);
        }
        byte[] body = rawBody == null ? new byte[0] : rawBody;
        if (!signatures.isValid(signatureHeader, body)) {
            return new WebhookHandling(WebhookResult.REJECTED_SIGNATURE, null, null);
        }
        String phoneNumberId = reader.phoneNumberId(body).orElse(null);
        return clinics.clinicIdOf(phoneNumberId)
                .map(clinicId -> new WebhookHandling(WebhookResult.ACCEPTED, phoneNumberId, clinicId))
                .orElseGet(() -> new WebhookHandling(WebhookResult.UNKNOWN_CLINIC, phoneNumberId, null));
    }
}
