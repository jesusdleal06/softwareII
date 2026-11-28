package co.edu.unipamplona.villadent.modules.reminders.application;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.SendDueRemindersUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import java.time.Clock;
import java.time.LocalDateTime;

public class SendDueRemindersService implements SendDueRemindersUseCase {

    private final ReminderRepository reminders;
    private final ReminderDeliveryService delivery;
    private final Clock clock;
    private final ClinicReminderPolicyPort policy;

    public SendDueRemindersService(
            ReminderRepository reminders,
            ReminderDeliveryService delivery,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        this.reminders = reminders;
        this.delivery = delivery;
        this.clock = clock;
        this.policy = policy;
    }

    @Override
    public int sendDue() {
        var due = reminders.findDue(LocalDateTime.ofInstant(clock.instant(), policy.zone()));
        due.forEach(reminder -> delivery.deliver(reminder.id()));
        return due.size();
    }
}
