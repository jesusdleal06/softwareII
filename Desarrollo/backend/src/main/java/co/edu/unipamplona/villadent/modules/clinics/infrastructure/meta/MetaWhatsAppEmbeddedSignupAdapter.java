package co.edu.unipamplona.villadent.modules.clinics.infrastructure.meta;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.MetaSignupConfig;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.MetaSignupException;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppEmbeddedSignupClient;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Talks to the Meta Graph API for the Embedded Signup v4 flow.
 *
 * <p>Only technical error codes and fbtrace ids are logged; access tokens, the exchange code and
 * the PIN are never written to logs.
 */
@Component
public class MetaWhatsAppEmbeddedSignupAdapter implements WhatsAppEmbeddedSignupClient {

    private static final Logger log = LoggerFactory.getLogger(MetaWhatsAppEmbeddedSignupAdapter.class);

    private final RestClient restClient;

    public MetaWhatsAppEmbeddedSignupAdapter(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public String exchangeCode(String code, MetaSignupConfig config) {
        try {
            ExchangeResponse response = restClient.post()
                    .uri(config.apiUrl() + "/" + config.graphVersion() + "/oauth/access_token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body("client_id=" + config.appId()
                            + "&client_secret=" + config.appSecret()
                            + "&code=" + code)
                    .retrieve()
                    .body(ExchangeResponse.class);
            if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
                throw new MetaSignupException("Meta did not return an access token", false);
            }
            return response.accessToken();
        } catch (MetaSignupException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            log.warn("Meta embedded signup token exchange failed: {}", exception.getClass().getSimpleName());
            throw new MetaSignupException("Meta token exchange failed", false, exception);
        }
    }

    @Override
    public void subscribeApp(String accessToken, String wabaId, MetaSignupConfig config) {
        try {
            restClient.post()
                    .uri(config.apiUrl() + "/" + config.graphVersion() + "/" + wabaId + "/subscribed_apps")
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException exception) {
            log.warn("Meta embedded signup subscribe failed for waba {}: {}",
                    wabaId, exception.getClass().getSimpleName());
            throw new MetaSignupException("Meta subscribe app failed", false, exception);
        }
    }

    @Override
    public void registerPhone(String accessToken, String phoneNumberId, String pin, MetaSignupConfig config) {
        try {
            restClient.post()
                    .uri(config.apiUrl() + "/" + config.graphVersion() + "/" + phoneNumberId + "/register")
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("messaging_product", "whatsapp", "pin", pin))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException exception) {
            log.warn("Meta embedded signup register failed for phone {}: {}",
                    phoneNumberId, exception.getClass().getSimpleName());
            boolean pinInvalid = exception instanceof RestClientResponseException response
                    && response.getStatusCode().value() == 400;
            throw new MetaSignupException("Meta register phone failed", pinInvalid, exception);
        }
    }

    record ExchangeResponse(@com.fasterxml.jackson.annotation.JsonProperty("access_token") String accessToken) {
    }
}
