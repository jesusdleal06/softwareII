package co.edu.unipamplona.villadent.modules.dentists.domain.model;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.dentists.domain.error.InvalidScheduleException;
import java.time.LocalTime;
import java.util.stream.Collectors;

public final class Schedule {

    private static final String OUTSIDE_HOURS_HEADER =
            "El horario debe quedar dentro de la jornada de la clínica: ";
    private static final String[] DAY_NAMES = {
        "lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"
    };

    private final Long id;
    private final Long dentistId;
    private final int dayOfWeek;
    private final LocalTime start;
    private final LocalTime end;
    private final boolean active;

    private Schedule(
            Long id,
            Long dentistId,
            int dayOfWeek,
            LocalTime start,
            LocalTime end,
            boolean active,
            ClinicSchedule clinicSchedule) {
        if (dentistId == null) {
            throw new InvalidScheduleException("El odontólogo del horario es obligatorio.");
        }
        if (dayOfWeek < 1 || dayOfWeek > 7) {
            throw new InvalidScheduleException("El día de la semana debe estar entre 1 y 7.");
        }
        if (start == null || end == null) {
            throw new InvalidScheduleException("La hora de inicio y la hora de fin son obligatorias.");
        }
        if (!end.isAfter(start)) {
            throw new InvalidScheduleException("La hora de fin debe ser posterior a la hora de inicio.");
        }
        if (clinicSchedule == null) {
            throw new InvalidScheduleException("La jornada de la clínica es obligatoria.");
        }
        validateClinicHours(clinicSchedule, dayOfWeek, start, end, active);
        this.id = id;
        this.dentistId = dentistId;
        this.dayOfWeek = dayOfWeek;
        this.start = start;
        this.end = end;
        this.active = active;
    }

    public static Schedule create(
            Long dentistId,
            int dayOfWeek,
            LocalTime start,
            LocalTime end,
            ClinicSchedule clinicSchedule) {
        return new Schedule(null, dentistId, dayOfWeek, start, end, true, clinicSchedule);
    }

    /**
     * Rebuilds a schedule read from the database. The stored row was already
     * validated when it was created, so clinic hours are not re-applied here.
     */
    public static Schedule restore(
            Long id,
            Long dentistId,
            int dayOfWeek,
            java.time.LocalTime start,
            java.time.LocalTime end,
            boolean active) {
        requireBasics(dentistId, dayOfWeek, start, end);
        return new Schedule(id, dentistId, dayOfWeek, start, end, active);
    }

    private static void requireBasics(
            Long dentistId, int dayOfWeek, java.time.LocalTime start, java.time.LocalTime end) {
        if (dentistId == null) {
            throw new InvalidScheduleException("El odontólogo del horario es obligatorio.");
        }
        if (dayOfWeek < 1 || dayOfWeek > 7) {
            throw new InvalidScheduleException("El día de la semana debe estar entre 1 y 7.");
        }
        if (start == null || end == null) {
            throw new InvalidScheduleException("La hora de inicio y la hora de fin son obligatorias.");
        }
        if (!end.isAfter(start)) {
            throw new InvalidScheduleException("La hora de fin debe ser posterior a la hora de inicio.");
        }
    }

    private Schedule(Long id, Long dentistId, int dayOfWeek, LocalTime start, LocalTime end, boolean active) {
        this.id = id;
        this.dentistId = dentistId;
        this.dayOfWeek = dayOfWeek;
        this.start = start;
        this.end = end;
        this.active = active;
    }

    public Schedule changeActive(boolean active, ClinicSchedule clinicSchedule) {
        return new Schedule(id, dentistId, dayOfWeek, start, end, active, clinicSchedule);
    }

    private static void validateClinicHours(
            ClinicSchedule clinicSchedule,
            int dayOfWeek,
            LocalTime start,
            LocalTime end,
            boolean active) {
        if (!active) {
            return;
        }
        if (!clinicSchedule.isOpenOn(dayOfWeek)) {
            throw new InvalidScheduleException(closedDay(dayOfWeek));
        }
        if (!clinicSchedule.allows(dayOfWeek, start, end)) {
            throw new InvalidScheduleException(outsideHours(clinicSchedule, dayOfWeek));
        }
    }

    /** Names the day the clinic closes, so the message is never about Saturday by default. */
    private static String closedDay(int dayOfWeek) {
        return "La clínica no atiende "
                + switch (dayOfWeek) {
                    case 1 -> "los lunes";
                    case 2 -> "los martes";
                    case 3 -> "los miércoles";
                    case 4 -> "los jueves";
                    case 5 -> "los viernes";
                    case 6 -> "los sábados";
                    case 7 -> "los domingos";
                    default -> throw new InvalidScheduleException(
                            "El día de la semana debe estar entre 1 y 7.");
                }
                + ".";
    }

    /**
     * Names the clinic's own opening window for that day, so the message never shows
     * another clinic's hours.
     */
    private static String outsideHours(ClinicSchedule clinicSchedule, int dayOfWeek) {
        String windows = clinicSchedule.shiftsOf(dayOfWeek).stream()
                .map(shift -> shift.start() + "-" + shift.end())
                .collect(Collectors.joining(" y "));
        return OUTSIDE_HOURS_HEADER + DAY_NAMES[dayOfWeek - 1] + " " + windows + ".";
    }

    public Long id() {
        return id;
    }

    public Long dentistId() {
        return dentistId;
    }

    public int dayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime start() {
        return start;
    }

    public LocalTime end() {
        return end;
    }

    public boolean isActive() {
        return active;
    }
}
