package co.edu.unipamplona.villadent.modules.reminders.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;

public final class Reminder {
    @java.lang.annotation.Target(java.lang.annotation.ElementType.CONSTRUCTOR)
    @interface Default {
    }

    public static final Duration RETRY_DELAY = Duration.ofMinutes(5);

    private final Long id;
    private final Long appointmentId;
    private final ReminderKind kind;
    private final LocalDateTime scheduledFor;
    private final LocalDateTime sentAt;
    private final ReminderStatus status;
    private final int attempts;
    private final String lastError;
    private final String whatsAppMessageId;
    private final Instant deliveredAt;

    public Reminder(
            Long id,
            Long appointmentId,
            ReminderKind kind,
            LocalDateTime scheduledFor,
            LocalDateTime sentAt,
            ReminderStatus status,
            int attempts,
            String lastError) {
        this(id, appointmentId, kind, scheduledFor, sentAt, status, attempts, lastError, null, null);
    }

    @Default
    public Reminder(
            Long id,
            Long appointmentId,
            ReminderKind kind,
            LocalDateTime scheduledFor,
            LocalDateTime sentAt,
            ReminderStatus status,
            int attempts,
            String lastError,
            String whatsAppMessageId,
            Instant deliveredAt) {
        if (appointmentId == null || scheduledFor == null) {
            throw new IllegalArgumentException("A reminder needs an appointment and a schedule.");
        }
        this.id = id;
        this.appointmentId = appointmentId;
        this.kind = Objects.requireNonNull(kind, "kind");
        this.scheduledFor = scheduledFor;
        this.sentAt = sentAt;
        this.status = Objects.requireNonNull(status, "status");
        this.attempts = attempts;
        this.lastError = lastError;
        this.whatsAppMessageId = whatsAppMessageId;
        this.deliveredAt = deliveredAt;
    }

    public static Reminder scheduled(Long appointmentId, ReminderKind kind, LocalDateTime scheduledFor) {
        return new Reminder(null, appointmentId, kind, scheduledFor, null, ReminderStatus.PROGRAMADO, 0, null);
    }

    public Reminder sent(LocalDateTime at) {
        return sent(at, null);
    }

    public Reminder sent(LocalDateTime at, String messageId) {
        return new Reminder(id, appointmentId, kind, scheduledFor, at, ReminderStatus.ENVIADO,
                attempts + 1, null, messageId, null);
    }

    public Reminder delivered(Instant at) {
        if (status != ReminderStatus.ENVIADO || deliveredAt != null || at == null) {
            return this;
        }
        return new Reminder(id, appointmentId, kind, scheduledFor, sentAt, status,
                attempts, lastError, whatsAppMessageId, at);
    }

    /** The provider has already accepted this send. This is not a new attempt or a retry. */
    public Reminder deliveryFailed(String error) {
        if (status != ReminderStatus.ENVIADO) {
            return this;
        }
        return new Reminder(id, appointmentId, kind, scheduledFor, sentAt, ReminderStatus.FALLIDO,
                attempts, error, whatsAppMessageId, deliveredAt);
    }

    public Reminder failed(String error, LocalDateTime now, int maxAttempts) {
        int nextAttempts = attempts + 1;
        return new Reminder(
                id,
                appointmentId,
                kind,
                now.plus(RETRY_DELAY),
                null,
                nextAttempts >= maxAttempts ? ReminderStatus.FALLIDO : ReminderStatus.PROGRAMADO,
                nextAttempts,
                error);
    }

    public Reminder cancelled() {
        return new Reminder(id, appointmentId, kind, scheduledFor, sentAt, ReminderStatus.CANCELADO,
                attempts, lastError, whatsAppMessageId, deliveredAt);
    }

    public boolean isDue(LocalDateTime now) {
        return status == ReminderStatus.PROGRAMADO && !scheduledFor.isAfter(now);
    }

    public Long id() {
        return id;
    }

    public Long appointmentId() {
        return appointmentId;
    }

    public ReminderKind kind() {
        return kind;
    }

    public LocalDateTime scheduledFor() {
        return scheduledFor;
    }

    public LocalDateTime sentAt() {
        return sentAt;
    }

    public ReminderStatus status() {
        return status;
    }

    public int attempts() {
        return attempts;
    }

    public String whatsAppMessageId() {
        return whatsAppMessageId;
    }

    public Instant deliveredAt() {
        return deliveredAt;
    }

    public String lastError() {
        return lastError;
    }
}
