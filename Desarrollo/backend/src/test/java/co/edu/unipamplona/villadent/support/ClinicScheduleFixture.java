package co.edu.unipamplona.villadent.support;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Clinic hours used by tests to build schedules directly. Production code reads
 * the hours from the database through GetClinicScheduleUseCase.
 */
public final class ClinicScheduleFixture {

    private static final DateTimeFormatter SPANISH_DAY =
            DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("es-CO"));

    private ClinicScheduleFixture() {
    }

    /**
     * The rejection a booking outside the clinic shifts of {@code date} must answer,
     * with the weekday in Spanish and the clinic's own windows of that day.
     */
    public static String outsideClinicHoursMessage(LocalDate date) {
        return "La clínica no atiende a esa hora: " + date.format(SPANISH_DAY) + " 08:00-12:00 y 14:00-18:00.";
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
