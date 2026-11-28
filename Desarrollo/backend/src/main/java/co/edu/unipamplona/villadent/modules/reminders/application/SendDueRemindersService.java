package co.edu.unipamplona.villadent.modules.reminders.application;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import java.time.Clock;
import java.time.LocalDateTime;

public class SendDueRemindersService implements SendDueRemindersUseCase {

    private final ReminderRepository reminders;
    private final ReminderDispatcher dispatcher;
    private final Clock clock;
    private final ClinicReminderPolicyPort policy;

    public SendDueRemindersService(
            ReminderRepository reminders,
            ReminderDispatcher dispatcher,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        this.reminders = reminders;
        this.dispatcher = dispatcher;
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
            dispatcher.dispatch(reminder.id());
        }
        return due.size();
    }
}
