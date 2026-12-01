package co.edu.unipamplona.villadent.modules.appointments.infrastructure.web;

import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetAvailabilityUseCase.AvailabilityResult;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Response of every availability read: only free slots, never patient or other appointment data. */
public record AvailabilityResponse(
        Long dentistId,
        LocalDate date,
        Long procedureId,
        List<String> slots) {

    private static final DateTimeFormatter SLOT_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * One mapping for the public and the staff read, so both screens print the same hour
     * for the same free slot.
     */
    public static AvailabilityResponse of(AvailabilityResult result) {
        return new AvailabilityResponse(
                result.dentistId(),
                result.date(),
                result.procedureId(),
                result.slots().stream().map(SLOT_FORMAT::format).toList());
    }
}
