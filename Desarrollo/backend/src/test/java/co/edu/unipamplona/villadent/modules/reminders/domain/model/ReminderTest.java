package co.edu.unipamplona.villadent.modules.reminders.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReminderTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 20, 10, 0);
    private static final Long APPOINTMENT_ID = 42L;

    @Test
    @DisplayName("CP-RF05-10: asynchronous failure preserves the send attempt and cannot be revived")
    void deliveryFailureDoesNotRetry() {
        Reminder sent = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.CONFIRMACION, NOW)
                .sent(NOW, "wamid.unit");
        Reminder failed = sent.deliveryFailed("131026: Message undeliverable");

        assertThat(failed.status()).isEqualTo(ReminderStatus.FALLIDO);
        assertThat(failed.attempts()).isEqualTo(1);
        assertThat(failed.scheduledFor()).isEqualTo(NOW);
        assertThat(failed.sentAt()).isEqualTo(NOW);
        assertThat(failed.lastError()).isEqualTo("131026: Message undeliverable");
        assertThat(failed.whatsAppMessageId()).isEqualTo("wamid.unit");
        assertThat(failed.delivered(Instant.EPOCH)).isSameAs(failed);
        assertThat(failed.deliveryFailed("duplicate")).isSameAs(failed);
    }

    @Test
    @DisplayName("CP-RF05-10: the first delivery timestamp wins without changing send state")
    void onlyFirstDeliveryCounts() {
        Reminder sent = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.CONFIRMACION, NOW)
                .sent(NOW, "wamid.unit");
        Reminder delivered = sent.delivered(Instant.EPOCH);

        assertThat(delivered.deliveredAt()).isEqualTo(Instant.EPOCH);
        assertThat(delivered.status()).isEqualTo(ReminderStatus.ENVIADO);
        assertThat(delivered.delivered(Instant.EPOCH.plusSeconds(1))).isSameAs(delivered);
        assertThat(sent.delivered(null)).isSameAs(sent);
    }

    @Test
    @DisplayName("CP-RF05-10: an asynchronous failure cannot change a pending or cancelled reminder")
    void onlySentRemindersCanFailDelivery() {
        Reminder pending = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.CONFIRMACION, NOW);
        Reminder cancelled = pending.cancelled();

        assertThat(pending.deliveryFailed("failed")).isSameAs(pending);
        assertThat(cancelled.deliveryFailed("failed")).isSameAs(cancelled);
        assertThat(cancelled.delivered(Instant.EPOCH)).isSameAs(cancelled);
    }

    @Test
    @DisplayName("A scheduled reminder starts pending, without id, sent time or error")
    void scheduledStartsProgramado() {
        Reminder reminder = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.CONFIRMACION, NOW);

        assertThat(reminder.id()).isNull();
        assertThat(reminder.appointmentId()).isEqualTo(APPOINTMENT_ID);
        assertThat(reminder.kind()).isEqualTo(ReminderKind.CONFIRMACION);
        assertThat(reminder.scheduledFor()).isEqualTo(NOW);
        assertThat(reminder.sentAt()).isNull();
        assertThat(reminder.status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(reminder.attempts()).isZero();
        assertThat(reminder.lastError()).isNull();
    }

    @Test
    @DisplayName("Sending marks the reminder sent and clears the previous error")
    void sentMarksEnviadoAndClearsTheError() {
        Reminder reminder = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.RECORDATORIO, NOW)
                .failed("Meta unavailable", NOW, 3)
                .sent(NOW.plusMinutes(5));

        assertThat(reminder.status()).isEqualTo(ReminderStatus.ENVIADO);
        assertThat(reminder.sentAt()).isEqualTo(NOW.plusMinutes(5));
        assertThat(reminder.attempts()).isEqualTo(2);
        assertThat(reminder.lastError()).isNull();
    }

    @Test
    @DisplayName("A failure below the maximum retries in five minutes and stays pending")
    void failureBelowTheLimitRetriesInFiveMinutes() {
        Reminder reminder = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.RECORDATORIO, NOW)
                .failed("Meta unavailable", NOW, 3);

        assertThat(reminder.status()).isEqualTo(ReminderStatus.PROGRAMADO);
        assertThat(reminder.scheduledFor()).isEqualTo(NOW.plus(Reminder.RETRY_DELAY));
        assertThat(reminder.attempts()).isEqualTo(1);
        assertThat(reminder.lastError()).isEqualTo("Meta unavailable");
    }

    @Test
    @DisplayName("Reaching the maximum attempts leaves the reminder failed")
    void failureAtTheLimitLeavesFallido() {
        Reminder reminder = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.RECORDATORIO, NOW)
                .failed("first", NOW, 2)
                .failed("second", NOW, 2);

        assertThat(reminder.status()).isEqualTo(ReminderStatus.FALLIDO);
        assertThat(reminder.attempts()).isEqualTo(2);
        assertThat(reminder.lastError()).isEqualTo("second");
    }

    @Test
    @DisplayName("Cancelling keeps the attempts, the sent time and the last error")
    void cancelledKeepsThePreviousValues() {
        Reminder reminder = new Reminder(
                        9L,
                        APPOINTMENT_ID,
                        ReminderKind.CONFIRMACION,
                        NOW,
                        NOW.plusMinutes(1),
                        ReminderStatus.ENVIADO,
                        1,
                        "previous")
                .cancelled();

        assertThat(reminder.id()).isEqualTo(9L);
        assertThat(reminder.status()).isEqualTo(ReminderStatus.CANCELADO);
        assertThat(reminder.attempts()).isEqualTo(1);
        assertThat(reminder.sentAt()).isEqualTo(NOW.plusMinutes(1));
        assertThat(reminder.lastError()).isEqualTo("previous");
    }

    @Test
    @DisplayName("A pending reminder is due at or after its scheduled time")
    void dueAtOrAfterTheScheduledTime() {
        Reminder pending = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.RECORDATORIO, NOW);

        assertThat(pending.isDue(NOW)).isTrue();
        assertThat(pending.isDue(NOW.plusMinutes(1))).isTrue();
    }

    @Test
    @DisplayName("A pending reminder is not due before its scheduled time")
    void notDueBeforeTheScheduledTime() {
        Reminder pending = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.RECORDATORIO, NOW);

        assertThat(pending.isDue(NOW.minusMinutes(1))).isFalse();
    }

    @Test
    @DisplayName("A sent reminder is never due again")
    void sentIsNotDue() {
        Reminder sent = Reminder.scheduled(APPOINTMENT_ID, ReminderKind.RECORDATORIO, NOW)
                .sent(NOW);

        assertThat(sent.isDue(NOW.plusDays(1))).isFalse();
    }

    @Test
    @DisplayName("A reminder without an appointment is rejected")
    void rejectsAMissingAppointment() {
        assertThatThrownBy(() -> Reminder.scheduled(null, ReminderKind.RECORDATORIO, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("A reminder without a schedule is rejected")
    void rejectsAMissingSchedule() {
        assertThatThrownBy(() -> Reminder.scheduled(APPOINTMENT_ID, ReminderKind.RECORDATORIO, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("A reminder without a kind is rejected")
    void rejectsAMissingKind() {
        assertThatThrownBy(() -> Reminder.scheduled(APPOINTMENT_ID, null, NOW))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("A reminder without a status is rejected")
    void rejectsAMissingStatus() {
        assertThatThrownBy(() -> new Reminder(
                        1L, APPOINTMENT_ID, ReminderKind.RECORDATORIO, NOW, null, null, 0, null))
                .isInstanceOf(NullPointerException.class);
    }
}
