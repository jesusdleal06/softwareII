package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicBranding;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import java.util.List;
import java.util.Optional;

public interface ClinicRepository {

    Optional<Clinic> findBySlug(String slug);

    Optional<Clinic> findByDomain(String domain);

    List<String> findVerifiedDomains();

    /** True when the domain belongs to a clinic, whether verified, unverified or inactive. */
    boolean isRegisteredDomain(String domain);

    Optional<Clinic> findById(Long id);

    ClinicSchedule findSchedule(Long clinicId);

    ClinicBranding findBranding(Long clinicId);

    String findPrivacyPolicy(Long clinicId);
}
