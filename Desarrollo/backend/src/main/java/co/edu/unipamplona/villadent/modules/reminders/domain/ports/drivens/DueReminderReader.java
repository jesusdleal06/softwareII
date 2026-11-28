package co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens;

import java.time.Instant;
import java.util.List;

/** Reads, across every clinic, which ones have a reminder due at the given instant. */
public interface DueReminderReader {

    List<Long> findDueClinicIds(Instant now);
}
