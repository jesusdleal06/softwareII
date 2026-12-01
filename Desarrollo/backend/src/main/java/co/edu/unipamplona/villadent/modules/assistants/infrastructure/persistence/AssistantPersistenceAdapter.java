package co.edu.unipamplona.villadent.modules.assistants.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.assistants.domain.model.Assistant;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens.AssistantRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class AssistantPersistenceAdapter implements AssistantRepository {

    private final AssistantJpaRepository assistants;
    private final AssistantPersistenceMapper mapper;

    public AssistantPersistenceAdapter(AssistantJpaRepository assistants, AssistantPersistenceMapper mapper) {
        this.assistants = assistants;
        this.mapper = mapper;
    }

    @Override
    public Optional<Assistant> findById(Long id) {
        return assistants.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<Assistant> findByUserId(Long userId) {
        return assistants.findByUserId(userId).map(mapper::toDomain);
    }

    @Override
    public List<Assistant> findAll() {
        return assistants.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public Assistant save(Assistant assistant) {
        AssistantJpaEntity entity = assistant.id() == null
                ? new AssistantJpaEntity()
                : assistants.findById(assistant.id()).orElseGet(AssistantJpaEntity::new);
        mapper.updateEntity(assistant, entity);
        return mapper.toDomain(assistants.save(entity));
    }
}
