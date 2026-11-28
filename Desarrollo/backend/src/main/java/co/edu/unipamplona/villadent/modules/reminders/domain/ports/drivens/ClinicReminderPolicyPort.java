package co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens;

import java.time.LocalTime;
import java.time.ZoneId;

/** Clinic rules a reminder depends on: its active flag, zone and two reminder times. */
public interface ClinicReminderPolicyPort {

    boolean isActive();

    ZoneId zone();

    LocalTime dayBefore();

    LocalTime sameDay();
}
