package co.edu.unipamplona.villadent.modules.verification.infrastructure.whatsapp;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicWhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.MarkWhatsAppReconnectionRequiredUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationReplySender;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import co.edu.unipamplona.villadent.shared.whatsapp.InternationalPhoneFormatter;
import co.edu.unipamplona.villadent.shared.whatsapp.MetaAuthenticationErrors;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Best effort courtesy reply through the free-form customer service window. Any failure is
 * swallowed: the verification is already complete when this runs.
 *
 * <p>The token and the number belong to the clinic of the current work and are resolved for
 * every reply, so a rotated token is used by the next message without a restart.
 */
public class WhatsAppVerificationReplySender implements VerificationReplySender {

    private final RestClient restClient;
    private final GetClinicWhatsAppCredentialsUseCase clinicCredentials;
    private final MarkWhatsAppReconnectionRequiredUseCase reconnection;

    public WhatsAppVerificationReplySender(
            String apiUrl,
            GetClinicWhatsAppCredentialsUseCase clinicCredentials,
            MarkWhatsAppReconnectionRequiredUseCase reconnection) {
        this.restClient = RestClient.builder().baseUrl(apiUrl).build();
        this.clinicCredentials = clinicCredentials;
        this.reconnection = reconnection;
    }

    @Override
    public void sendReply(String phone, String text) {
        long clinicId = TenantContext.requireClinicId();
        Optional<ClinicWhatsAppCredentials> clinic = clinicCredentials.forClinic(clinicId);
        if (clinic.isEmpty()
                || isBlank(clinic.get().token())
                || isBlank(clinic.get().phoneNumberId())) {
            return;
        }
        ClinicWhatsAppCredentials credentials = clinic.get();
        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "to", InternationalPhoneFormatter.toInternational(phone),
                "type", "text",
                "text", Map.of("body", text));
        try {
            restClient.post()
                    .uri("/{phoneNumberId}/messages", credentials.phoneNumberId())
                    .header("Authorization", "Bearer " + credentials.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException failure) {
            if (failure instanceof RestClientResponseException response
                    && MetaAuthenticationErrors.isAuthenticationError(response)) {
                reconnection.markRequiresReconnection(clinicId);
            }
            // Courtesy reply only: never affect the verification outcome.
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
