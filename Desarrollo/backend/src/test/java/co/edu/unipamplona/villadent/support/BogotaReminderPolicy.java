package co.edu.unipamplona.villadent.support;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import java.time.LocalTime;
import java.time.ZoneId;

/** Villadent's reminder rules: Bogota, 18:00 the day before and 08:00 the same day. */
public record BogotaReminderPolicy() implements ClinicReminderPolicyPort {

    public static final ZoneId ZONE = ZoneId.of("America/Bogota");
    public static final LocalTime DAY_BEFORE = LocalTime.of(18, 0);
    public static final LocalTime SAME_DAY = LocalTime.of(8, 0);

    @Override
    public boolean isActive() {
        return true;
    }

    @Override
    public ZoneId zone() {
        return ZONE;
    }

    @Override
    public LocalTime dayBefore() {
        return DAY_BEFORE;
    }

    @Override
    public LocalTime sameDay() {
        return SAME_DAY;
    }

    @Override
    public boolean hasConfirmationTemplate() {
        return true;
    }
}
