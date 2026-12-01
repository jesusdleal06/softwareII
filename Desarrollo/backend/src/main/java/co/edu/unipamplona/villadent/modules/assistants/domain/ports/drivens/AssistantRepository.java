package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.assistants.domain.model.Assistant;
import java.util.List;
import java.util.Optional;

public interface AssistantRepository {

    Optional<Assistant> findById(Long id);

    Optional<Assistant> findByUserId(Long userId);

    List<Assistant> findAll();

    Assistant save(Assistant assistant);
}
