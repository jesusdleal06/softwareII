package co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens;

import java.time.LocalTime;
import java.time.ZoneId;

/** Clinic rules a reminder depends on: its zone and its two reminder times. */
public interface ClinicReminderPolicyPort {

    ZoneId zone();

    LocalTime dayBefore();

    LocalTime sameDay();
}
