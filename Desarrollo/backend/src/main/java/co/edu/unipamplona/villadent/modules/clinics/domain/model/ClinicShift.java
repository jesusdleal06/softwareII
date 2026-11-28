package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import java.time.LocalTime;

public record ClinicShift(String name, LocalTime start, LocalTime end) {

    public ClinicShift {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre del turno es obligatorio.");
        }
        if (start == null || end == null) {
            throw new IllegalArgumentException("La hora de inicio y la hora de fin son obligatorias.");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("La hora de fin debe ser posterior a la hora de inicio.");
        }
    }

    public boolean contains(LocalTime otherStart, LocalTime otherEnd) {
        return !otherStart.isBefore(start) && !otherEnd.isAfter(end);
    }
}
