package co.edu.unipamplona.villadent.modules.clinics.infrastructure.config;

import co.edu.unipamplona.villadent.modules.clinics.application.ReleaseClinicDomainService;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ReleaseClinicDomainUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.PlatformClinicRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring of the S3 domain release, kept in its own configuration so the clinic
 * settings and platform configuration stay untouched.
 */
@Configuration
public class ReleaseClinicDomainWiring {

    @Bean
    public ReleaseClinicDomainUseCase releaseClinicDomainUseCase(PlatformClinicRepository clinics) {
        return new ReleaseClinicDomainService(clinics);
    }
}
