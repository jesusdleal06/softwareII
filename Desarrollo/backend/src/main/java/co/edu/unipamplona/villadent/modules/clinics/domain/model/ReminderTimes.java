package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import java.time.LocalTime;

public record ReminderTimes(LocalTime dayBefore, LocalTime sameDay) {

    public ReminderTimes {
        if (dayBefore == null || sameDay == null) {
            throw new IllegalArgumentException("Las horas de los recordatorios son obligatorias.");
        }
    }
}
