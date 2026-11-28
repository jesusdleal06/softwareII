package co.edu.unipamplona.villadent.modules.reminders.application;

/**
 * Delivers one reminder and records its failure, if any, in a separate
 * transaction. The try/catch lives outside the delivery transaction on purpose:
 * catching inside it would leave the transaction rollback-only and lose the
 * attempt.
 */
public class ReminderDispatcher {

    private final ReminderDeliveryService delivery;
    private final ReminderFailureRecorder failures;

    public ReminderDispatcher(ReminderDeliveryService delivery, ReminderFailureRecorder failures) {
        this.delivery = delivery;
        this.failures = failures;
    }

    public void dispatch(Long reminderId) {
        try {
            delivery.deliver(reminderId);
        } catch (RuntimeException exception) {
            failures.record(reminderId, exception);
        }
    }
}
