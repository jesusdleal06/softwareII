package co.edu.unipamplona.villadent.modules.reminders.domain.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Reminder times: a morning appointment is reminded the day before, an afternoon
 * one the same day. Each clinic sets the two times; the constants below are the
 * platform defaults.
 */
public final class ReminderSchedule {

    public static final LocalTime MORNING_REMINDER = LocalTime.of(18, 0);
    public static final LocalTime AFTERNOON_REMINDER = LocalTime.of(8, 0);
    public static final LocalTime NOON = LocalTime.NOON;

    private ReminderSchedule() {
    }

    public static LocalDateTime forAppointment(LocalDate date, LocalTime time) {
        return forAppointment(date, time, MORNING_REMINDER, AFTERNOON_REMINDER);
    }

    public static LocalDateTime forAppointment(
            LocalDate date, LocalTime time, LocalTime dayBefore, LocalTime sameDay) {
        return time.isBefore(NOON)
                ? date.minusDays(1).atTime(dayBefore)
                : date.atTime(sameDay);
    }

    public static LocalDateTime dueAtOrNow(LocalDate date, LocalTime time, LocalDateTime now) {
        return dueAtOrNow(date, time, now, MORNING_REMINDER, AFTERNOON_REMINDER);
    }

    public static LocalDateTime dueAtOrNow(
            LocalDate date, LocalTime time, LocalDateTime now, LocalTime dayBefore, LocalTime sameDay) {
        LocalDateTime scheduled = forAppointment(date, time, dayBefore, sameDay);
        return scheduled.isAfter(now) ? scheduled : now;
    }
}
