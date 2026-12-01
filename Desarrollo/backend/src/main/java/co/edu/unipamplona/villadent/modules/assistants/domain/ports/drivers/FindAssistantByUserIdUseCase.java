package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

import java.util.Optional;

public interface FindAssistantByUserIdUseCase {
    Optional<AssistantResult> findByUserId(Long userId);
}
