package co.edu.unipamplona.villadent.modules.reminders.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.reminders.domain.model.Reminder;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface ReminderPersistenceMapper {

    @Mapping(target = "id", expression = "java(reminder.id())")
    @Mapping(target = "appointmentId", expression = "java(reminder.appointmentId())")
    @Mapping(target = "channel", constant = "WHATSAPP")
    @Mapping(target = "kind", expression = "java(reminder.kind())")
    @Mapping(target = "scheduledFor", expression = "java(toInstant(reminder.scheduledFor(), zone))")
    @Mapping(target = "sentAt", expression = "java(toInstant(reminder.sentAt(), zone))")
    @Mapping(target = "status", expression = "java(reminder.status())")
    @Mapping(target = "attempts", expression = "java(reminder.attempts())")
    @Mapping(target = "lastError", expression = "java(reminder.lastError())")
    @Mapping(target = "whatsAppMessageId", expression = "java(reminder.whatsAppMessageId())")
    @Mapping(target = "deliveredAt", expression = "java(reminder.deliveredAt())")
    void updateEntity(Reminder reminder, @MappingTarget ReminderJpaEntity entity, @Context ZoneId zone);

    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "appointmentId", source = "entity.appointmentId")
    @Mapping(target = "kind", source = "entity.kind")
    @Mapping(target = "scheduledFor", expression = "java(toLocalDateTime(entity.getScheduledFor(), zone))")
    @Mapping(target = "sentAt", expression = "java(toLocalDateTime(entity.getSentAt(), zone))")
    @Mapping(target = "status", source = "entity.status")
    @Mapping(target = "attempts", source = "entity.attempts")
    @Mapping(target = "lastError", source = "entity.lastError")
    @Mapping(target = "sent", ignore = true)
    @Mapping(target = "delivered", ignore = true)
    @Mapping(target = "deliveryFailed", ignore = true)
    Reminder toDomain(ReminderJpaEntity entity, @Context ZoneId zone);

    default Instant toInstant(LocalDateTime value, ZoneId zone) {
        return value == null ? null : value.atZone(zone).toInstant();
    }

    default LocalDateTime toLocalDateTime(Instant value, ZoneId zone) {
        return value == null ? null : LocalDateTime.ofInstant(value, zone);
    }
}
