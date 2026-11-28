package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;

public interface GetClinicScheduleUseCase {

    ClinicSchedule getSchedule(long clinicId);
}
