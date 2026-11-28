package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSlug;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.FindClinicBySlugUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import java.util.Optional;

public class FindClinicBySlugService implements FindClinicBySlugUseCase {

    private final ClinicRepository clinics;

    public FindClinicBySlugService(ClinicRepository clinics) {
        this.clinics = clinics;
    }

    @Override
    public Optional<Clinic> findBySlug(String slug) {
        ClinicSlug requiredSlug = new ClinicSlug(slug);
        return clinics.findBySlug(requiredSlug.value());
    }
}
