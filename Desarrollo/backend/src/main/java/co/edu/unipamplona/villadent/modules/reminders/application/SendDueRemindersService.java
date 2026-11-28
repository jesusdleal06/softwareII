package co.edu.unipamplona.villadent.modules.reminders.application;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import java.time.Clock;
import java.time.LocalDateTime;

public class SendDueRemindersService implements SendDueRemindersUseCase {

    private final ReminderRepository reminders;
    private final ReminderDeliveryService delivery;
    private final ReminderFailureRecorder failures;
    private final Clock clock;
    private final ClinicReminderPolicyPort policy;

    public SendDueRemindersService(
            ReminderRepository reminders,
            ReminderDeliveryService delivery,
            ReminderFailureRecorder failures,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        this.reminders = reminders;
        this.delivery = delivery;
        this.failures = failures;
        this.clock = clock;
        this.policy = policy;
    }

    @Override
    public int sendDue() {
        var due = reminders.findDue(LocalDateTime.ofInstant(clock.instant(), policy.zone()));
        // Each reminder is isolated: one broken delivery rolls back its own
        // transaction and is recorded separately, so the rest of the batch of
        // this clinic still goes out.
        for (var reminder : due) {
            try {
                delivery.deliver(reminder.id());
            } catch (RuntimeException exception) {
                failures.record(reminder.id(), exception);
            }
        }
        return due.size();
    }
}
