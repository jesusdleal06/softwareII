package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicSettingsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;

public class GetClinicSettingsService implements GetClinicSettingsUseCase {

    private final GetPublicClinicProfileUseCase profiles;
    private final ClinicRepository clinics;

    public GetClinicSettingsService(GetPublicClinicProfileUseCase profiles, ClinicRepository clinics) {
        this.profiles = profiles;
        this.clinics = clinics;
    }

    @Override
    public ClinicSettingsView get(long clinicId) {
        return new ClinicSettingsView(
                profiles.getById(clinicId),
                clinics.findReminderTimes(clinicId));
    }
}
