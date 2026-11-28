package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ListPlatformClinicsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.PlatformClinicSummary;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.PlatformClinicRepository;
import java.util.List;

public class ListPlatformClinicsService implements ListPlatformClinicsUseCase {

    private final PlatformClinicRepository clinics;

    public ListPlatformClinicsService(PlatformClinicRepository clinics) {
        this.clinics = clinics;
    }

    @Override
    public List<PlatformClinicSummary> list() {
        return clinics.findAll().stream()
                .map(clinic -> PlatformClinicSummaries.of(
                        clinic,
                        clinics.findVerifiedDomain(clinic.id()).orElse(null)))
                .toList();
    }
}
