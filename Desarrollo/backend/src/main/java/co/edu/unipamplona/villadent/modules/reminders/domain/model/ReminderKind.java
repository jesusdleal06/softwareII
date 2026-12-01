package co.edu.unipamplona.villadent.modules.reminders.domain.model;

/**
 * What a reminder is for. A confirmation goes out as soon as the appointment is
 * booked or rescheduled; the reminder goes out before the appointment.
 */
public enum ReminderKind {
    CONFIRMACION,
    RECORDATORIO
}
