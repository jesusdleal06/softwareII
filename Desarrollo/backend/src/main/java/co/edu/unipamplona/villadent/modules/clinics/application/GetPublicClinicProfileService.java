package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicNotFoundException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSlug;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;

public class GetPublicClinicProfileService implements GetPublicClinicProfileUseCase {

    private final ClinicRepository clinics;

    public GetPublicClinicProfileService(ClinicRepository clinics) {
        this.clinics = clinics;
    }

    @Override
    public PublicClinicProfile getBySlug(String slug) {
        ClinicSlug requiredSlug = new ClinicSlug(slug);
        Clinic clinic = clinics.findBySlug(requiredSlug.value())
                .filter(Clinic::active)
                .orElseThrow(ClinicNotFoundException::new);
        return profileOf(clinic);
    }

    @Override
    public PublicClinicProfile getById(long clinicId) {
        Clinic clinic = clinics.findById(clinicId)
                .filter(Clinic::active)
                .orElseThrow(ClinicNotFoundException::new);
        return profileOf(clinic);
    }

    private PublicClinicProfile profileOf(Clinic clinic) {
        Long clinicId = clinic.id();
        return new PublicClinicProfile(
                clinic,
                clinics.findSchedule(clinicId),
                clinics.findBranding(clinicId),
                clinics.findPrivacyPolicy(clinicId));
    }
}
