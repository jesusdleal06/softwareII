package co.edu.unipamplona.villadent.support;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Clinic hours used by tests to build schedules directly. Production code reads
 * the hours from the database through GetClinicScheduleUseCase.
 */
public final class ClinicScheduleFixture {

    private ClinicScheduleFixture() {
    }

    public static ClinicSchedule villadent() {
        List<ClinicDaySchedule> days = new ArrayList<>();
        for (int day = 1; day <= 5; day++) {
            days.add(new ClinicDaySchedule(day, List.of(
                    new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(12, 0)),
                    new ClinicShift("Tarde", LocalTime.of(14, 0), LocalTime.of(18, 0)))));
        }
        days.add(new ClinicDaySchedule(6, List.of()));
        days.add(new ClinicDaySchedule(7, List.of(
                new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(13, 0)))));
        return new ClinicSchedule(days);
    }
}
