package co.edu.unipamplona.villadent.modules.verification.infrastructure.whatsapp;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicWhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.error.VerificationDeliveryException;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationSender;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.shared.whatsapp.InternationalPhoneFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Sends the phone verification code through the WhatsApp account of the clinic of
 * the current work.
 *
 * <p>The credentials are asked for on every send and never kept here: a rotated
 * token or a changed template is used by the next send without a restart, and a
 * clinic can never send with the number of another one. A clinic without a usable
 * row fails instead of falling back to a global value.
 */
public class WhatsAppVerificationSender implements VerificationSender {

    private final RestClient restClient;
    private final GetClinicWhatsAppCredentialsUseCase clinicCredentials;

    public WhatsAppVerificationSender(
            String apiUrl,
            GetClinicWhatsAppCredentialsUseCase clinicCredentials) {
        this.restClient = RestClient.builder().baseUrl(apiUrl).build();
        this.clinicCredentials = clinicCredentials;
    }

    @Override
    public void sendVerificationCode(String phone, String code) {
        ClinicWhatsAppCredentials clinic = clinicCredentials
                .forClinic(TenantContext.requireClinicId())
                .orElseThrow(VerificationDeliveryException::new);
        String templateName = clinic.verificationTemplate();
        if (isBlank(templateName)) {
            throw new VerificationDeliveryException();
        }

        Map<String, Object> bodyParameter = Map.of("type", "text", "text", code);
        Map<String, Object> bodyComponent = Map.of(
                "type", "body",
                "parameters", List.of(bodyParameter));
        Map<String, Object> buttonParameter = Map.of("type", "text", "text", code);
        Map<String, Object> buttonComponent = Map.of(
                "type", "button",
                "sub_type", "url",
                "index", "0",
                "parameters", List.of(buttonParameter));
        Map<String, Object> template = Map.of(
                "name", templateName,
                "language", Map.of("code", clinic.language()),
                "components", List.of(bodyComponent, buttonComponent));
        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "to", InternationalPhoneFormatter.toInternational(phone),
                "type", "template",
                "template", template);

        try {
            restClient.post()
                    .uri("/{phoneNumberId}/messages", clinic.phoneNumberId())
                    .header("Authorization", "Bearer " + clinic.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException exception) {
            throw new VerificationDeliveryException(exception);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
