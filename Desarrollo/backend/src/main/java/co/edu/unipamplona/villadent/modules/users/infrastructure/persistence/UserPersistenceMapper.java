package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = CentralMapperConfig.class)
public interface UserPersistenceMapper {

    /**
     * The second factor columns (V23) are ignored on purpose: they are read only from
     * Hibernate's side and written by {@code MfaJdbcAdapter}, so saving the identity of
     * an account never writes them back from a stale copy.
     */
    @Mapping(target = "id", expression = "java(user.id())")
    @Mapping(target = "name", expression = "java(user.name())")
    @Mapping(target = "email", expression = "java(user.email())")
    @Mapping(target = "passwordHash", expression = "java(user.passwordHash())")
    @Mapping(target = "active", expression = "java(user.isActive())")
    @Mapping(target = "emailVerifiedAt", expression = "java(user.emailVerifiedAt())")
    @Mapping(target = "mustChangePassword", expression = "java(user.mustChangePassword())")
    @Mapping(target = "roleId", source = "roleId")
    @Mapping(target = "clinicId", ignore = true)
    @Mapping(target = "mfaSecretCiphertext", ignore = true)
    @Mapping(target = "mfaActivatedAt", ignore = true)
    @Mapping(target = "mfaLastStep", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateEntity(User user, Long roleId, @MappingTarget UserJpaEntity entity);

    default User toDomain(UserJpaEntity entity, Role role) {
        return new User(
                entity.getId(),
                entity.getName(),
                entity.getEmail(),
                entity.getPasswordHash(),
                role,
                entity.isActive(),
                entity.getClinicId(),
                entity.getEmailVerifiedAt(),
                entity.getMfaSecretCiphertext(),
                entity.getMfaActivatedAt(),
                entity.getMfaLastStep(),
                entity.isMustChangePassword());
    }
}
