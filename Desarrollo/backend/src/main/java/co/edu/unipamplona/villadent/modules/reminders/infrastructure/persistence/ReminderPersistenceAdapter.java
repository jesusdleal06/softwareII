package co.edu.unipamplona.villadent.modules.reminders.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderKind;
import co.edu.unipamplona.villadent.modules.reminders.domain.model.ReminderStatus;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ReminderRepository;
import co.edu.unipamplona.villadent.shared.tenancy.ClinicSettings;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class ReminderPersistenceAdapter implements ReminderRepository {

    private final ReminderJpaRepository reminders;
    private final ReminderPersistenceMapper mapper;
    private final ClinicSettings settings;

    public ReminderPersistenceAdapter(
            ReminderJpaRepository reminders,
            ReminderPersistenceMapper mapper,
            ClinicSettings settings) {
        this.reminders = reminders;
        this.mapper = mapper;
        this.settings = settings;
    }

    @Override
    public Optional<Reminder> findById(Long id) {
        ZoneId zone = settings.zone();
        return reminders.findById(id).map(entity -> mapper.toDomain(entity, zone));
    }

    @Override
    public Optional<Reminder> findByWhatsAppMessageIdForUpdate(String messageId) {
        ZoneId zone = settings.zone();
        return reminders.findByWhatsAppMessageId(messageId).map(entity -> mapper.toDomain(entity, zone));
    }

    @Override
    public List<Reminder> findProgrammedByAppointmentId(Long appointmentId) {
        ZoneId zone = settings.zone();
        return reminders.findByAppointmentIdAndStatusOrderByIdAsc(
                        appointmentId, ReminderStatus.PROGRAMADO)
                .stream()
                .map(entity -> mapper.toDomain(entity, zone))
                .toList();
    }

    @Override
    public Optional<Reminder> findLatestByAppointmentId(Long appointmentId) {
        ZoneId zone = settings.zone();
        return reminders.findFirstByAppointmentIdOrderByIdDesc(appointmentId)
                .map(entity -> mapper.toDomain(entity, zone));
    }

    @Override
    public Optional<Reminder> findLatestByAppointmentIdAndKind(
            Long appointmentId, ReminderKind kind) {
        ZoneId zone = settings.zone();
        return reminders.findFirstByAppointmentIdAndKindOrderByIdDesc(appointmentId, kind)
                .map(entity -> mapper.toDomain(entity, zone));
    }

    @Override
    public List<Reminder> findDue(LocalDateTime now) {
        ZoneId zone = settings.zone();
        return reminders.findByStatusAndScheduledForLessThanEqualOrderByScheduledForAsc(
                        ReminderStatus.PROGRAMADO, now.atZone(zone).toInstant())
                .stream()
                .map(entity -> mapper.toDomain(entity, zone))
                .toList();
    }

    @Override
    public void flush() {
        reminders.flush();
    }

    @Override
    public Reminder save(Reminder reminder) {
        ZoneId zone = settings.zone();
        ReminderJpaEntity entity = reminder.id() == null
                ? new ReminderJpaEntity()
                : reminders.findById(reminder.id()).orElseGet(ReminderJpaEntity::new);
        mapper.updateEntity(reminder, entity, zone);
        return mapper.toDomain(reminders.save(entity), zone);
    }
}
