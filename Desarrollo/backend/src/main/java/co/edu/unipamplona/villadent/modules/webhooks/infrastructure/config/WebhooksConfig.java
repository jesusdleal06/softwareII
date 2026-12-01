package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.config;

import co.edu.unipamplona.villadent.modules.webhooks.application.WhatsAppWebhookService;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.ClinicPhoneNumberIndex;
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

    /**
     * The app secret of the platform: one Meta app serves every clinic (spec 5.6).
     * The default is empty on purpose, and an empty secret rejects every event
     * instead of accepting traffic nobody signed.
     */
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
            InboundMessageHandler handler) {
        return new WhatsAppWebhookService(signatureVerifier, reader, clinics, messages, handler);
    }
}
