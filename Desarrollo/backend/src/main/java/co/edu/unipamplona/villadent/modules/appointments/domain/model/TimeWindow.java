package co.edu.unipamplona.villadent.modules.appointments.domain.model;

import java.time.LocalTime;
import java.util.Optional;

/** A dentist schedule block, independent of the module that owns schedules. */
public record TimeWindow(LocalTime start, LocalTime end) {

    public TimeWindow {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new IllegalArgumentException("A time window needs a start before its end.");
        }
    }

    /** The part of this window that also falls inside {@code other}, if they share any time at all. */
    public Optional<TimeWindow> overlap(TimeWindow other) {
        LocalTime from = start.isAfter(other.start) ? start : other.start;
        LocalTime to = end.isBefore(other.end) ? end : other.end;
        return to.isAfter(from) ? Optional.of(new TimeWindow(from, to)) : Optional.empty();
    }

    /** Whether {@code time} falls inside this window; the end is exclusive. */
    public boolean contains(LocalTime time) {
        return !time.isBefore(start) && time.isBefore(end);
    }
}
