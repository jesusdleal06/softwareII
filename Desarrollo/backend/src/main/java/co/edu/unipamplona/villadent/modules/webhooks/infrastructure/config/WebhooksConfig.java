package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.config;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.RecordWhatsAppAccountEventUseCase;
import co.edu.unipamplona.villadent.modules.webhooks.application.WhatsAppWebhookService;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.ClinicPhoneNumberIndex;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.DeliveryStatusHandler;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.InboundMessageHandler;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WebhookSignatureVerifier;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppInboundMessageReader;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.WhatsAppWebhookReader;
import co.edu.unipamplona.villadent.modules.webhooks.infrastructure.security.HmacSha256WebhookSignatureVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WebhooksConfig {

    @Bean
    public WebhookSignatureVerifier webhookSignatureVerifier(
            @Value("${app.whatsapp.app-secret:}") String appSecret) {
        return new HmacSha256WebhookSignatureVerifier(appSecret);
    }

    @Bean
    public WhatsAppWebhookService whatsAppWebhookService(
            WebhookSignatureVerifier signatureVerifier,
            WhatsAppWebhookReader reader,
            ClinicPhoneNumberIndex clinics,
            WhatsAppInboundMessageReader messages,
            RecordWhatsAppAccountEventUseCase accountEvents,
            InboundMessageHandler handler,
            DeliveryStatusHandler deliveryStatuses) {
        return new WhatsAppWebhookService(
                signatureVerifier, reader, clinics, messages, accountEvents, handler, deliveryStatuses);
    }
}
