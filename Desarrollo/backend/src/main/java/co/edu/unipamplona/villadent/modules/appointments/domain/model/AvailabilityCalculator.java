package co.edu.unipamplona.villadent.modules.appointments.domain.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Hour grid of a procedure: starts are offered every {@code durationMinutes}, so a
 * 60-minute procedure offers 08:00, 09:00 and 10:00 and never 08:30, which the visitor
 * could not hold next to the hour before it. A slot is offered only when the whole
 * procedure fits inside a schedule block, the slot is not in the past and it does not
 * overlap an occupying appointment of the same dentist.
 *
 * <p>The grid belongs to the chosen procedure, not to the clinic: the same rule serves
 * every clinic and every duration the catalog accepts.
 */
public final class AvailabilityCalculator {

    private AvailabilityCalculator() {
    }

    public static List<LocalTime> availableSlots(
            LocalDate date,
            LocalDateTime now,
            int durationMinutes,
            List<TimeWindow> windows,
            List<Appointment> appointments) {
        requirePositive(durationMinutes);
        if (date.isBefore(now.toLocalDate())) {
            return List.of();
        }
        Set<LocalTime> slots = new TreeSet<>();
        for (TimeWindow window : windows) {
            for (LocalTime start = window.start();
                    !start.plusMinutes(durationMinutes).isAfter(window.end());
                    start = start.plusMinutes(durationMinutes)) {
                if (!isPast(date, now, start)
                        && isFree(date, durationMinutes, appointments, start)) {
                    slots.add(start);
                }
            }
        }
        return List.copyOf(slots);
    }

    /**
     * Whether {@code start} can be booked for a procedure of that duration: the whole
     * procedure fits inside one of the day's windows, it did not start already and no
     * appointment of the dentist overlaps it.
     *
     * <p>The write paths accept any time that fits, not only the starts the grid offers:
     * the grid is a suggestion of the picker, while a manual or rescheduled appointment
     * may sit at a start between two offered ones.
     */
    public static boolean isBookable(
            LocalDate date,
            LocalDateTime now,
            int durationMinutes,
            List<TimeWindow> windows,
            List<Appointment> appointments,
            LocalTime start) {
        requirePositive(durationMinutes);
        if (date.isBefore(now.toLocalDate()) || isPast(date, now, start)) {
            return false;
        }
        boolean fits = windows.stream()
                .anyMatch(window -> !start.isBefore(window.start())
                        && !start.plusMinutes(durationMinutes).isAfter(window.end()));
        return fits && isFree(date, durationMinutes, appointments, start);
    }

    private static void requirePositive(int durationMinutes) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("The procedure duration must be positive.");
        }
    }

    private static boolean isPast(LocalDate date, LocalDateTime now, LocalTime start) {
        return date.equals(now.toLocalDate()) && !start.isAfter(now.toLocalTime());
    }

    private static boolean isFree(
            LocalDate date,
            int durationMinutes,
            List<Appointment> appointments,
            LocalTime start) {
        return appointments.stream()
                .noneMatch(appointment -> appointment.overlaps(date, start, durationMinutes));
    }
}
