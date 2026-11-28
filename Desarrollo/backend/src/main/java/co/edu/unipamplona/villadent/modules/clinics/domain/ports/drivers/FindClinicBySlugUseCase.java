package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import java.util.Optional;

public interface FindClinicBySlugUseCase {

    Optional<Clinic> findBySlug(String slug);
}
