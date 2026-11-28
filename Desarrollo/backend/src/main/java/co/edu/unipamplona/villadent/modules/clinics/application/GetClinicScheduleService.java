package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicScheduleUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;

public class GetClinicScheduleService implements GetClinicScheduleUseCase {

    private final ClinicRepository clinics;

    public GetClinicScheduleService(ClinicRepository clinics) {
        this.clinics = clinics;
    }

    @Override
    public ClinicSchedule getSchedule(long clinicId) {
        return clinics.findSchedule(clinicId);
    }
}
