package co.edu.unipamplona.villadent.modules.dentists.infrastructure.web;

import java.util.List;

/**
 * A creation without {@code schedules} gives the new dentist the clinic's opening hours,
 * so a new clinic can take appointments without configuring each dentist by hand.
 */
public record RegisterDentistRequest(
        String name,
        String specialty,
        Long userId,
        List<RegisterScheduleRequest> schedules) {
}
