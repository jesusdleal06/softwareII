package co.edu.unipamplona.villadent.modules.reminders.infrastructure.scheduling;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.DueReminderReader;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * One global poll for every clinic. Each clinic is processed in its own context, so
 * its reminders are read and sent under its own row level security and its own
 * credentials, and a clinic that fails never stops the rest.
 */
@Component
@ConditionalOnProperty(name = "app.reminders.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final SendDueRemindersUseCase sendDueReminders;
    private final DueReminderReader dueReminders;
    private final Clock clock;

    public ReminderScheduler(
            SendDueRemindersUseCase sendDueReminders,
            DueReminderReader dueReminders,
            Clock clock) {
        this.sendDueReminders = sendDueReminders;
        this.dueReminders = dueReminders;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.reminders.poll-interval-ms:60000}")
    public void poll() {
        List<Long> clinicIds;
        try {
            clinicIds = dueReminders.findDueClinicIds(clock.instant());
        } catch (RuntimeException exception) {
            log.warn("Reminder polling could not read the clinics with due reminders", exception);
            return;
        }
        for (Long clinicId : clinicIds) {
            TenantContext.runWith(clinicId, () -> sendDue(clinicId));
        }
    }

    private void sendDue(Long clinicId) {
        try {
            int sent = sendDueReminders.sendDue();
            if (sent > 0) {
                log.info("Processed {} due reminders for clinic {}", sent, clinicId);
            }
        } catch (RuntimeException exception) {
            log.warn("Reminder polling failed for clinic {}", clinicId, exception);
        }
    }
}
