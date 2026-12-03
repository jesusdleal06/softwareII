package co.edu.unipamplona.villadent.modules.reminders.application;

import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetReminderAppointmentUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.ReminderAppointment;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderMessage;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderSender;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public class ReminderDeliveryService {

    private final ReminderRepository reminders;
    private final GetReminderAppointmentUseCase appointments;
    private final ManageLinkIssuer manageLinks;
    private final ReminderSender sender;
    private final Clock clock;
    private final ClinicReminderPolicyPort policy;

    public ReminderDeliveryService(
            ReminderRepository reminders,
            GetReminderAppointmentUseCase appointments,
            ManageLinkIssuer manageLinks,
            ReminderSender sender,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        this.reminders = reminders;
        this.appointments = appointments;
        this.manageLinks = manageLinks;
        this.sender = sender;
        this.clock = clock;
        this.policy = policy;
    }

    /**
     * Delivers one programmed reminder.
     *
     * <p>Failures are intentionally not handled here: the whole delivery is one
     * transaction, and a partial commit (for example a new manage-link hash
     * without the message that carries it) would break the link the patient
     * already got. The caller records the attempt in its own transaction, after
     * this one has rolled back.
     *
     * <p>It always runs in its own transaction: the scheduler and the
     * after-commit hook both call it with no transaction of their own, and a
     * commit hook must never join the transaction that has just finished.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliver(Long reminderId) {
        if (!policy.isActive()) {
            return;
        }
        Optional<Reminder> found = reminders.findById(reminderId);
        if (found.isEmpty() || found.get().status() != ReminderStatus.PROGRAMADO) {
            return;
        }
        Reminder reminder = found.get();
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), policy.zone());
        Optional<ReminderAppointment> appointment = appointments.find(reminder.appointmentId());
        if (appointment.isEmpty()
                || !appointment.get().active()
                || !appointment.get().future()) {
            reminders.save(reminder.cancelled());
            return;
        }
        ReminderAppointment view = appointment.get();
        // Only the reminder carries a manage link. The confirmation must not
        // issue one: it would rotate the hash and break the link the patient
        // receives with the reminder.
        String manageUrl = null;
        String manageToken = null;
        if (reminder.kind() == ReminderKind.RECORDATORIO) {
            var link = manageLinks.issue(view.id());
            manageUrl = link.url();
            manageToken = link.token();
        }
        String messageId = sender.send(new ReminderMessage(
                reminder.kind(),
                view.patientName(),
                view.patientPhone(),
                view.date(),
                view.time(),
                view.dentistName(),
                view.procedureName(),
                manageUrl,
                manageToken));
        reminders.save(reminder.sent(now, messageId));
    }
}
