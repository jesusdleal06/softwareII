package co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReminderRepository {

    Optional<Reminder> findById(Long id);

    /** Looks up and locks a send in the current clinic until the receipt transaction commits. */
    Optional<Reminder> findByWhatsAppMessageIdForUpdate(String messageId);

    List<Reminder> findProgrammedByAppointmentId(Long appointmentId);

    Optional<Reminder> findLatestByAppointmentId(Long appointmentId);

    Optional<Reminder> findLatestByAppointmentIdAndKind(Long appointmentId, ReminderKind kind);

    List<Reminder> findDue(LocalDateTime now);

    Reminder save(Reminder reminder);

    /** Flushes pending changes so the partial unique index sees the cancelled row first. */
    void flush();
}
