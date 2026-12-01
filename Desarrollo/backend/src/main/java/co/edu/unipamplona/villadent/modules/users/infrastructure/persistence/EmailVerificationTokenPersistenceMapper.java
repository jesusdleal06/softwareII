package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationToken;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface EmailVerificationTokenPersistenceMapper {

    @Mapping(target = "id", expression = "java(token.id())")
    @Mapping(target = "userId", expression = "java(token.userId())")
    @Mapping(target = "tokenHash", expression = "java(token.tokenHash())")
    @Mapping(target = "expiresAt", expression = "java(token.expiresAt())")
    @Mapping(target = "usedAt", expression = "java(token.usedAt())")
    @Mapping(target = "createdBy", expression = "java(token.createdBy())")
    @Mapping(target = "createdAt", expression = "java(token.createdAt())")
    void updateEntity(EmailVerificationToken token, @MappingTarget EmailVerificationTokenJpaEntity entity);

    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "userId", source = "entity.userId")
    @Mapping(target = "tokenHash", source = "entity.tokenHash")
    @Mapping(target = "expiresAt", source = "entity.expiresAt")
    @Mapping(target = "usedAt", source = "entity.usedAt")
    @Mapping(target = "createdBy", source = "entity.createdBy")
    @Mapping(target = "createdAt", source = "entity.createdAt")
    EmailVerificationToken toDomain(EmailVerificationTokenJpaEntity entity);
}
