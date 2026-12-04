package co.edu.unipamplona.villadent.modules.verification.infrastructure.config;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.MarkWhatsAppReconnectionRequiredUseCase;
import co.edu.unipamplona.villadent.modules.patients.domain.ports.drivers.NormalizePhoneUseCase;
import co.edu.unipamplona.villadent.modules.verification.application.ConsumeVerificationTokenService;
import co.edu.unipamplona.villadent.modules.verification.application.ExchangeVerificationTokenService;
import co.edu.unipamplona.villadent.modules.verification.application.ReceiveInboundMessageService;
import co.edu.unipamplona.villadent.modules.verification.application.RequestVerificationCodeService;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ConsumeVerificationTokenUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ExchangeVerificationTokenUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ReceiveInboundMessageUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.RequestVerificationCodeUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.ActiveAppointmentLookup;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.AfterCommitScheduler;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationCodeRepository;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationReplySender;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationSecrets;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens.VerificationTokenRepository;
import co.edu.unipamplona.villadent.modules.verification.infrastructure.security.SecureVerificationSecrets;
import co.edu.unipamplona.villadent.modules.verification.infrastructure.whatsapp.WhatsAppVerificationReplySender;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
public class VerificationConfig {

    @Bean
    public VerificationSecrets verificationSecrets() {
        return new SecureVerificationSecrets();
    }

    @Bean
    public RequestVerificationCodeUseCase requestVerificationCodeUseCase(
            NormalizePhoneUseCase normalizePhone,
            VerificationCodeRepository codes,
            VerificationSecrets secrets,
            Clock clock,
            @Value("${app.verification.max-codes-per-phone-per-hour:3}") int maxCodesPerPhonePerHour,
            @Value("${app.verification.max-codes-per-ip-per-hour:10}") int maxCodesPerIpPerHour) {
        return new RequestVerificationCodeService(
                normalizePhone,
                codes,
                secrets,
                clock,
                maxCodesPerPhonePerHour,
                maxCodesPerIpPerHour);
    }

    @Bean
    public ReceiveInboundMessageUseCase receiveInboundMessageUseCase(
            NormalizePhoneUseCase normalizePhone,
            VerificationCodeRepository codes,
            VerificationSecrets secrets,
            VerificationReplySender replySender,
            AfterCommitScheduler afterCommit,
            Clock clock) {
        return new ReceiveInboundMessageService(
                normalizePhone, codes, secrets, replySender, afterCommit, clock);
    }

    @Bean
    public ExchangeVerificationTokenUseCase exchangeVerificationTokenUseCase(
            VerificationCodeRepository codes,
            VerificationTokenRepository tokens,
            VerificationSecrets secrets,
            ActiveAppointmentLookup activeAppointments,
            Clock clock) {
        return new ExchangeVerificationTokenService(codes, tokens, secrets, activeAppointments, clock);
    }

    @Bean
    public ConsumeVerificationTokenUseCase consumeVerificationTokenUseCase(
            VerificationTokenRepository tokens,
            VerificationSecrets secrets,
            NormalizePhoneUseCase normalizePhone,
            Clock clock) {
        return new ConsumeVerificationTokenService(tokens, secrets, normalizePhone, clock);
    }

    @Bean
    @Profile("!e2e")
    public VerificationReplySender verificationReplySender(
            @Value("${app.whatsapp.api-url:https://graph.facebook.com/v21.0}") String apiUrl,
            GetClinicWhatsAppCredentialsUseCase clinicCredentials,
            MarkWhatsAppReconnectionRequiredUseCase reconnection) {
        // Only the API base URL is platform wide: token and number belong to the
        // clinic of the current work and are resolved for every reply.
        return new WhatsAppVerificationReplySender(apiUrl, clinicCredentials, reconnection);
    }

    @Bean
    @Profile("e2e")
    public VerificationReplySender noopVerificationReplySender() {
        return (phone, text) -> {
            // The e2e profile never calls Meta.
        };
    }
}
