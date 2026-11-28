package co.edu.unipamplona.villadent.modules.clinics.domain.model;

import java.util.List;

public record ClinicDaySchedule(int dayOfWeek, List<ClinicShift> shifts) {

    public ClinicDaySchedule {
        if (dayOfWeek < 1 || dayOfWeek > 7) {
            throw new IllegalArgumentException("El día de la semana debe estar entre 1 y 7.");
        }
        shifts = shifts == null ? List.of() : List.copyOf(shifts);
    }
}
