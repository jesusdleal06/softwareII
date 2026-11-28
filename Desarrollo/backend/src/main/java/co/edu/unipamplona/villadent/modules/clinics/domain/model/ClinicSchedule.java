package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

public record ClinicSchedule(List<ClinicDaySchedule> days) {

    private static final int FIRST_DAY = 1;
    private static final int LAST_DAY = 7;

    public ClinicSchedule {
        Map<Integer, ClinicDaySchedule> byDay = new TreeMap<>();
        if (days != null) {
            for (ClinicDaySchedule day : days) {
                if (byDay.put(day.dayOfWeek(), day) != null) {
                    throw new IllegalArgumentException("No se puede repetir el día de la semana.");
                }
            }
        }
        List<ClinicDaySchedule> week = new ArrayList<>();
        IntStream.rangeClosed(FIRST_DAY, LAST_DAY)
                .forEach(day -> week.add(byDay.getOrDefault(day, new ClinicDaySchedule(day, List.of()))));
        days = List.copyOf(week);
    }

    public List<ClinicShift> shiftsOf(int dayOfWeek) {
        return days.stream()
                .filter(day -> day.dayOfWeek() == dayOfWeek)
                .findFirst()
                .map(ClinicDaySchedule::shifts)
                .orElse(List.of());
    }

    public boolean isOpenOn(int dayOfWeek) {
        return !shiftsOf(dayOfWeek).isEmpty();
    }

    public boolean allows(int dayOfWeek, LocalTime start, LocalTime end) {
        return shiftsOf(dayOfWeek).stream().anyMatch(shift -> shift.contains(start, end));
    }

    /** Hours every clinic gets when the platform provisions it. */
    public static ClinicSchedule platformDefault() {
        return villadent();
    }

    public static ClinicSchedule villadent() {
        List<ClinicDaySchedule> week = new ArrayList<>();
        for (int day = 1; day <= 5; day++) {
            week.add(new ClinicDaySchedule(day, List.of(
                    new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(12, 0)),
                    new ClinicShift("Tarde", LocalTime.of(14, 0), LocalTime.of(18, 0)))));
        }
        week.add(new ClinicDaySchedule(6, List.of()));
        week.add(new ClinicDaySchedule(7, List.of(
                new ClinicShift("Mañana", LocalTime.of(8, 0), LocalTime.of(13, 0)))));
        return new ClinicSchedule(week);
    }
}
