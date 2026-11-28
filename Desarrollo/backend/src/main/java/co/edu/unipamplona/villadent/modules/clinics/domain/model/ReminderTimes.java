package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import java.time.LocalTime;

public record ReminderTimes(LocalTime dayBefore, LocalTime sameDay) {

    public static final LocalTime DEFAULT_DAY_BEFORE = LocalTime.of(18, 0);
    public static final LocalTime DEFAULT_SAME_DAY = LocalTime.of(8, 0);

    public ReminderTimes {
        if (dayBefore == null || sameDay == null) {
            throw new IllegalArgumentException("Las horas de los recordatorios son obligatorias.");
        }
    }

    /** The times a clinic without configuration uses. */
    public static ReminderTimes defaults() {
        return new ReminderTimes(DEFAULT_DAY_BEFORE, DEFAULT_SAME_DAY);
    }
}
