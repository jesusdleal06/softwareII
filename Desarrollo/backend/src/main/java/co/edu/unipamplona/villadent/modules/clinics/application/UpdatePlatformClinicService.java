package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicSettingsException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.PlatformClinicSummary;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.UpdatePlatformClinicUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.PlatformClinicRepository;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import java.util.Locale;

public class UpdatePlatformClinicService implements UpdatePlatformClinicUseCase {

    private static final String DOMAIN = "^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$";

    private final PlatformClinicRepository clinics;

    public UpdatePlatformClinicService(PlatformClinicRepository clinics) {
        this.clinics = clinics;
    }

    @Override
    public PlatformClinicSummary update(long clinicId, UpdatePlatformClinicCommand command) {
        boolean hasActive = command != null && command.active() != null;
        boolean hasDomain = command != null
                && command.customDomain() != null
                && !command.customDomain().isBlank();
        if (hasActive == hasDomain) {
            throw new InvalidClinicSettingsException(
                    "Envía solo el estado activo o el dominio personalizado.");
        }
        clinics.findById(clinicId)
                .orElseThrow(() -> new NotFoundException("No se encontró la clínica."));
        String domain;
        if (hasActive) {
            clinics.setActive(clinicId, command.active());
            domain = clinics.findVerifiedDomain(clinicId).orElse(null);
        } else {
            domain = normalizeDomain(command.customDomain());
            clinics.setCustomDomain(clinicId, domain);
        }
        Clinic updated = clinics.findById(clinicId)
                .orElseThrow(() -> new NotFoundException("No se encontró la clínica."));
        return PlatformClinicSummaries.of(updated, domain);
    }

    private String normalizeDomain(String customDomain) {
        String domain = customDomain.trim().toLowerCase(Locale.ROOT);
        if (domain.length() > 253 || !domain.matches(DOMAIN)) {
            throw new InvalidClinicSettingsException("El dominio personalizado no es válido.");
        }
        return domain;
    }
}
