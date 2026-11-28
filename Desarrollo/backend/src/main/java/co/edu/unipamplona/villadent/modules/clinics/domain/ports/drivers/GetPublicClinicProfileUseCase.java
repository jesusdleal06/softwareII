package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicBranding;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;

public interface GetPublicClinicProfileUseCase {

    PublicClinicProfile getBySlug(String slug);

    PublicClinicProfile getById(long clinicId);

    record PublicClinicProfile(
            Clinic clinic,
            ClinicSchedule schedule,
            ClinicBranding branding,
            String privacyPolicy) {
    }
}
