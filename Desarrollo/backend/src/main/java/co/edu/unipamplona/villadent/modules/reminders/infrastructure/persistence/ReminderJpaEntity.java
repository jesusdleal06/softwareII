package co.edu.unipamplona.villadent.modules.reminders.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.TenantId;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "recordatorios")
public class ReminderJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_recordatorio")
    private Long id;

    @Column(name = "id_cita", nullable = false)
    private Long appointmentId;

    @Column(name = "canal", nullable = false)
    private String channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false)
    private ReminderKind kind;

    @Column(name = "programado_para", nullable = false)
    private Instant scheduledFor;

    @Column(name = "fecha_envio")
    private Instant sentAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_envio", nullable = false)
    private ReminderStatus status;

    @Column(name = "intentos", nullable = false)
    private int attempts;

    @Column(name = "ultimo_error")
    private String lastError;

    @Column(name = "id_mensaje_whatsapp", length = 128)
    private String whatsAppMessageId;

    @Column(name = "fecha_entrega")
    private Instant deliveredAt;

    public String getWhatsAppMessageId() {
        return whatsAppMessageId;
    }

    public void setWhatsAppMessageId(String whatsAppMessageId) {
        this.whatsAppMessageId = whatsAppMessageId;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(Instant deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    @CreationTimestamp
    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "actualizado_en", nullable = false)
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public String getChannel() {
        return channel;
    }

    public ReminderKind getKind() {
        return kind;
    }

    public Instant getScheduledFor() {
        return scheduledFor;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public ReminderStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setAppointmentId(Long appointmentId) {
        this.appointmentId = appointmentId;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public void setKind(ReminderKind kind) {
        this.kind = kind;
    }

    public void setScheduledFor(Instant scheduledFor) {
        this.scheduledFor = scheduledFor;
    }

    public void setSentAt(Instant sentAt) {
        this.sentAt = sentAt;
    }

    public void setStatus(ReminderStatus status) {
        this.status = status;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }
    // Tenant discriminator managed by Hibernate (@TenantId). No accessors on purpose:
    // Hibernate sets it on persist and filters every query by the current tenant.
    @TenantId
    @Column(name = "id_clinica", nullable = false)
    private Long clinicId;

}
