package co.edu.unipamplona.villadent.modules.appointments.application;

import co.edu.unipamplona.villadent.modules.appointments.domain.error.ClinicClosedException;
import co.edu.unipamplona.villadent.modules.appointments.domain.error.OutsideClinicHoursException;
import co.edu.unipamplona.villadent.modules.appointments.domain.error.SlotTakenException;
import co.edu.unipamplona.villadent.modules.appointments.domain.model.TimeWindow;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicScheduleUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ListSchedulesUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ScheduleResult;
import co.edu.unipamplona.villadent.shared.error.DomainException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * The windows a dentist can actually be booked in: the intersection of their active
 * rows for the weekday and the clinic shifts of that day.
 *
 * <p>The availability read path and every write path share this calculation, so a
 * dentist row left over from wider opening hours is neither offered nor booked.
 */
public class EffectiveAvailability {

    private final ListSchedulesUseCase schedules;
    private final GetClinicScheduleUseCase clinicSchedules;
    private final LongSupplier clinicId;

    public EffectiveAvailability(
            ListSchedulesUseCase schedules,
            GetClinicScheduleUseCase clinicSchedules,
            LongSupplier clinicId) {
        this.schedules = schedules;
        this.clinicSchedules = clinicSchedules;
        this.clinicId = clinicId;
    }

    /** The dentist's active windows of that weekday, clipped to the clinic shifts. */
    public List<TimeWindow> windowsFor(Long dentistId, LocalDate date) {
        return dayFor(dentistId, date).windows();
    }

    /**
     * Everything a booking of that weekday needs: the clinic's own shifts, the windows
     * the dentist keeps of them, and the wording of an out-of-hours rejection. One read
     * of the clinic schedule feeds all three.
     */
    public DayAvailability dayFor(Long dentistId, LocalDate date) {
        int dayOfWeek = date.getDayOfWeek().getValue();
        List<TimeWindow> clinicWindows = clinicSchedules.getSchedule(clinicId.getAsLong())
                .shiftsOf(dayOfWeek).stream()
                .map(shift -> new TimeWindow(shift.start(), shift.end()))
                .toList();
        List<TimeWindow> windows = schedules.listByDentist(dentistId).stream()
                .filter(ScheduleResult::active)
                .filter(schedule -> schedule.dayOfWeek() == dayOfWeek)
                .map(schedule -> new TimeWindow(schedule.start(), schedule.end()))
                .flatMap(dentistWindow -> clinicWindows.stream()
                        .map(dentistWindow::overlap)
                        .flatMap(Optional::stream))
                .toList();
        return new DayAvailability(dayOfWeek, clinicWindows, windows);
    }

    /** One weekday: the clinic's shifts and the part of them the dentist works. */
    public record DayAvailability(
            int dayOfWeek, List<TimeWindow> clinicWindows, List<TimeWindow> windows) {

        private static final String[] DAY_NAMES = {
            "lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"
        };

        public DayAvailability {
            clinicWindows = List.copyOf(clinicWindows);
            windows = List.copyOf(windows);
        }

        /**
         * Whether the clinic opens that day but not at {@code time}, so the slot is not
         * offered because of the opening hours and not because somebody took it.
         */
        public boolean clinicClosedAt(LocalTime time) {
            return !clinicWindows.isEmpty()
                    && clinicWindows.stream().noneMatch(window -> window.contains(time));
        }

        /**
         * The rejection of a time that cannot be booked that weekday: the closed-day code when
         * the clinic has no shifts that weekday at all, the clinic-hours code naming the real
         * windows when the clinic is closed at that time, and the given conflict detail
         * otherwise. Creation and both reschedule paths share this decision, so they answer
         * the same code with the same wording.
         */
        public DomainException rejection(LocalTime time, String conflictDetail) {
            if (clinicWindows.isEmpty()) {
                return new ClinicClosedException(closedDayMessage());
            }
            if (clinicClosedAt(time)) {
                return new OutsideClinicHoursException(outsideClinicHoursMessage());
            }
            return new SlotTakenException(conflictDetail);
        }

        /**
         * The closed-day sentence the public day picker already shows: the clinic does not
         * open that weekday at all, so the weekday is named in plural and another day offered.
         */
        public String closedDayMessage() {
            String weekday = DAY_NAMES[dayOfWeek - 1];
            return "La clínica no abre los " + (weekday.endsWith("s") ? weekday : weekday + "s")
                    + ". Elige otro día.";
        }

        /**
         * The rejection of a time outside the clinic hours, worded like the schedule
         * rule: the weekday in Spanish and this clinic's real windows of that day.
         */
        public String outsideClinicHoursMessage() {
            String shifts = clinicWindows.stream()
                    .map(window -> window.start() + "-" + window.end())
                    .collect(Collectors.joining(" y "));
            return "La clínica no atiende a esa hora: " + DAY_NAMES[dayOfWeek - 1] + " " + shifts + ".";
        }
    }
}
