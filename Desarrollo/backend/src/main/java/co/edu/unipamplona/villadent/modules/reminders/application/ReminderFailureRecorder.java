package co.edu.unipamplona.villadent.modules.reminders.application;

import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records a failed delivery attempt on its own transaction.
 *
 * <p>It must run after the delivery transaction has rolled back: reusing that
 * transaction would make it rollback-only and any write would be discarded with
 * an {@code UnexpectedRollbackException}, leaving the attempt uncounted.
 */
public class ReminderFailureRecorder {

    private static final int MAX_ATTEMPTS = 3;

    private final ReminderRepository reminders;
    private final Clock clock;
    private final ClinicReminderPolicyPort policy;

    public ReminderFailureRecorder(
            ReminderRepository reminders,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        this.reminders = reminders;
        this.clock = clock;
        this.policy = policy;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long reminderId, RuntimeException exception) {
        reminders.findById(reminderId)
                .filter(reminder -> reminder.status() == ReminderStatus.PROGRAMADO)
                .ifPresent(reminder -> {
                    LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), policy.zone());
                    reminders.save(reminder.failed(errorMessage(exception), now, MAX_ATTEMPTS));
                });
    }

    static String errorMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            message = exception.getClass().getSimpleName();
        }
        return limitError(message);
    }

    static String limitError(String message) {
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
