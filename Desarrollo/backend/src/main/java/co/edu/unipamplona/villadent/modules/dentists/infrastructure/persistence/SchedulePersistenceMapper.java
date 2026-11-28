package co.edu.unipamplona.villadent.modules.dentists.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.dentists.domain.model.Schedule;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface SchedulePersistenceMapper {

    @Mapping(target = "id", expression = "java(schedule.id())")
    @Mapping(target = "dentistId", expression = "java(schedule.dentistId())")
    @Mapping(target = "dayOfWeek", expression = "java(schedule.dayOfWeek())")
    @Mapping(target = "start", expression = "java(schedule.start())")
    @Mapping(target = "end", expression = "java(schedule.end())")
    @Mapping(target = "active", expression = "java(schedule.isActive())")
    void updateEntity(Schedule schedule, @MappingTarget ScheduleJpaEntity entity);

    default Schedule toDomain(ScheduleJpaEntity entity) {
        return Schedule.restore(
                entity.getId(),
                entity.getDentistId(),
                entity.getDayOfWeek(),
                entity.getStart(),
                entity.getEnd(),
                entity.isActive());
    }
}
