package co.edu.unipamplona.villadent.modules.reminders.application;

import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.GetReminderAppointmentUseCase;
import co.edu.unipamplona.villadent.modules.appointments.domain.ports.drivers.ReminderAppointment;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderSchedule;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.CancelReminderUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivers.ScheduleReminderUseCase;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.AfterCommitExecutor;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ClinicReminderPolicyPort;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

public class ScheduleReminderService implements ScheduleReminderUseCase {

    private final GetReminderAppointmentUseCase appointments;
    private final ReminderRepository reminders;
    private final ReminderDispatcher dispatcher;
    private final AfterCommitExecutor afterCommit;
    private final CancelReminderUseCase cancelReminder;
    private final Clock clock;
    private final ClinicReminderPolicyPort policy;

    public ScheduleReminderService(
            GetReminderAppointmentUseCase appointments,
            ReminderRepository reminders,
            ReminderDispatcher dispatcher,
            AfterCommitExecutor afterCommit,
            CancelReminderUseCase cancelReminder,
            Clock clock,
            ClinicReminderPolicyPort policy) {
        this.appointments = appointments;
        this.reminders = reminders;
        this.dispatcher = dispatcher;
        this.afterCommit = afterCommit;
        this.cancelReminder = cancelReminder;
        this.clock = clock;
        this.policy = policy;
    }

    @Override
    @Transactional
    public void schedule(Long appointmentId) {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), policy.zone());
        Optional<ReminderAppointment> appointment = appointments.find(appointmentId);
        if (appointment.isEmpty()
                || !appointment.get().active()
                || !appointment.get().future()) {
            cancelReminder.cancel(appointmentId);
            return;
        }
        ReminderAppointment view = appointment.get();
        LocalDateTime scheduledFor = ReminderSchedule.dueAtOrNow(
                view.date(), view.time(), now, policy.dayBefore(), policy.sameDay());
        reminders.findProgrammedByAppointmentId(appointmentId)
                .ifPresent(existing -> {
                    reminders.save(existing.cancelled());
                    reminders.flush();
                });
        Reminder saved = reminders.save(Reminder.scheduled(appointmentId, scheduledFor));
        if (saved.isDue(now) && policy.isActive()) {
            // The booking still holds the clinic row lock taken by nextCode();
            // the message leaves only after this transaction commits. A deactivated
            // clinic keeps its reminder pending without burning an attempt.
            Long reminderId = saved.id();
            afterCommit.execute(() -> dispatcher.dispatch(reminderId));
        }
    }
}
