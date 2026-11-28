package co.edu.unipamplona.villadent.modules.clinics.infrastructure.config;

import co.edu.unipamplona.villadent.modules.clinics.application.FindClinicBySlugService;
import co.edu.unipamplona.villadent.modules.clinics.application.GetClinicWhatsAppCredentialsService;
import co.edu.unipamplona.villadent.modules.clinics.application.GetClinicScheduleService;
import co.edu.unipamplona.villadent.modules.clinics.application.GetPublicClinicProfileService;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.FindClinicBySlugUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicScheduleUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import co.edu.unipamplona.villadent.modules.clinics.infrastructure.security.AesGcmCredentialCipher;
import co.edu.unipamplona.villadent.modules.clinics.infrastructure.security.UnconfiguredCredentialCipher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClinicConfig {

    @Bean
    public FindClinicBySlugUseCase findClinicBySlugUseCase(ClinicRepository clinics) {
        return new FindClinicBySlugService(clinics);
    }

    @Bean
    public GetPublicClinicProfileUseCase getPublicClinicProfileUseCase(ClinicRepository clinics) {
        return new GetPublicClinicProfileService(clinics);
    }

    @Bean
    public GetClinicScheduleUseCase getClinicScheduleUseCase(ClinicRepository clinics) {
        return new GetClinicScheduleService(clinics);
    }

    @Bean
    public GetClinicWhatsAppCredentialsUseCase getClinicWhatsAppCredentialsUseCase(
            ClinicRepository clinics, CredentialCipher cipher) {
        return new GetClinicWhatsAppCredentialsService(clinics, cipher);
    }

    @Bean
    public CredentialCipher credentialCipher(
            @Value("${app.credentials-key:}") String credentialsKey) {
        if (credentialsKey == null || credentialsKey.isBlank()) {
            return new UnconfiguredCredentialCipher();
        }
        return new AesGcmCredentialCipher(credentialsKey);
    }
}
