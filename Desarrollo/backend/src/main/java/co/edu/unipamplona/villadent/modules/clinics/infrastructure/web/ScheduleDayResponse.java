package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import java.util.List;

public record ScheduleDayResponse(int dayOfWeek, List<ShiftResponse> shifts) {
}
