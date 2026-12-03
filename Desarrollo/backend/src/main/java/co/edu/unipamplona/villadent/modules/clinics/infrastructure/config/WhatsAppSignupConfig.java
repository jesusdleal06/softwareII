package co.edu.unipamplona.villadent.modules.clinics.infrastructure.config;

import co.edu.unipamplona.villadent.modules.clinics.application.CompleteWhatsAppEmbeddedSignupService;
import co.edu.unipamplona.villadent.modules.clinics.application.GetWhatsAppConnectionStatusService;
import co.edu.unipamplona.villadent.modules.clinics.application.MarkWhatsAppReconnectionRequiredService;
import co.edu.unipamplona.villadent.modules.clinics.application.RecordWhatsAppAccountEventService;
import co.edu.unipamplona.villadent.modules.clinics.application.StartWhatsAppEmbeddedSignupService;
import co.edu.unipamplona.villadent.modules.clinics.application.UpdateWhatsAppTemplatesService;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.MetaSignupConfig;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.CompleteWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetWhatsAppConnectionStatusUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.MarkWhatsAppReconnectionRequiredUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.RecordWhatsAppAccountEventUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.StartWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.UpdateWhatsAppTemplatesUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppEmbeddedSignupClient;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRateLimiter;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Clock;

/**
 * Wires the Embedded Signup use cases. The Meta HTTP client and the JDBC
 * repository are component/ repository beans; the configuration record is built
 * from the app.whatsapp.* properties.
 */
@Configuration
public class WhatsAppSignupConfig {

    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    public MetaSignupConfig metaSignupConfig(
            @Value("${app.whatsapp.app-id:}") String appId,
            @Value("${app.whatsapp.app-secret:}") String appSecret,
            @Value("${app.whatsapp.config-id:}") String configId,
            @Value("${app.whatsapp.graph-version:v23.0}") String graphVersion,
            @Value("${app.whatsapp.api-url:https://graph.facebook.com/v21.0}") String apiUrl) {
        return new MetaSignupConfig(appId, appSecret, configId, graphVersion, apiUrl);
    }

    @Bean
    public StartWhatsAppEmbeddedSignupUseCase startWhatsAppEmbeddedSignupUseCase(
            MetaSignupConfig config,
            WhatsAppSignupRepository repository,
            WhatsAppSignupRateLimiter rateLimiter,
            Clock clock) {
        return new StartWhatsAppEmbeddedSignupService(config, repository, rateLimiter, clock);
    }

    @Bean
    public CompleteWhatsAppEmbeddedSignupUseCase completeWhatsAppEmbeddedSignupUseCase(
            MetaSignupConfig config,
            WhatsAppSignupRepository repository,
            WhatsAppEmbeddedSignupClient client,
            CredentialCipher cipher,
            WhatsAppSignupRateLimiter rateLimiter,
            Clock clock) {
        return new CompleteWhatsAppEmbeddedSignupService(
                config, repository, client, cipher, rateLimiter, clock);
    }

    @Bean
    public GetWhatsAppConnectionStatusUseCase getWhatsAppConnectionStatusUseCase(
            WhatsAppSignupRepository repository) {
        return new GetWhatsAppConnectionStatusService(repository);
    }

    @Bean
    public UpdateWhatsAppTemplatesUseCase updateWhatsAppTemplatesUseCase(
            WhatsAppSignupRepository repository) {
        return new UpdateWhatsAppTemplatesService(repository);
    }

    @Bean
    public RecordWhatsAppAccountEventUseCase recordWhatsAppAccountEventUseCase(
            WhatsAppSignupRepository repository,
            Clock clock) {
        return new RecordWhatsAppAccountEventService(repository, clock);
    }

    @Bean
    public MarkWhatsAppReconnectionRequiredUseCase markWhatsAppReconnectionRequiredUseCase(
            WhatsAppSignupRepository repository,
            Clock clock) {
        return new MarkWhatsAppReconnectionRequiredService(repository, clock);
    }
}
