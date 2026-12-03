package co.edu.unipamplona.villadent.modules.assistants.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.assistants.domain.model.Assistant;
import co.edu.unipamplona.villadent.modules.assistants.domain.model.AssistantProfile;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface AssistantPersistenceMapper {

    @Mapping(target = "id", expression = "java(assistant.id())")
    @Mapping(target = "userId", expression = "java(assistant.userId())")
    @Mapping(target = "active", expression = "java(assistant.isActive())")
    @Mapping(target = "firstName", expression = "java(assistant.profile().firstName())")
    @Mapping(target = "secondName", expression = "java(assistant.profile().secondName())")
    @Mapping(target = "firstSurname", expression = "java(assistant.profile().firstSurname())")
    @Mapping(target = "secondSurname", expression = "java(assistant.profile().secondSurname())")
    @Mapping(target = "photoUrl", expression = "java(assistant.profile().photoUrl())")
    @Mapping(target = "photoPublicId", expression = "java(assistant.profile().photoPublicId())")
    @Mapping(target = "description", expression = "java(assistant.profile().description())")
    @Mapping(target = "position", expression = "java(assistant.profile().position())")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateEntity(Assistant assistant, @MappingTarget AssistantJpaEntity entity);

    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "userId", source = "entity.userId")
    @Mapping(target = "active", source = "entity.active")
    @Mapping(target = "profile", source = "entity")
    @Mapping(target = "changeActive", ignore = true)
    @Mapping(target = "changeIdentity", ignore = true)
    Assistant toDomain(AssistantJpaEntity entity);

    AssistantProfile toProfile(AssistantJpaEntity entity);
}
