package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ReminderTimes;

/** The clinic settings screen: the public profile plus the reminder times. */
public interface GetClinicSettingsUseCase {

    ClinicSettingsView get(long clinicId);

    record ClinicSettingsView(
            GetPublicClinicProfileUseCase.PublicClinicProfile profile,
            ReminderTimes reminderTimes) {
    }
}
