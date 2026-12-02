package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

public interface SetAssistantActiveUseCase {
    AssistantResult setActive(Long id, boolean active);
}
