package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

public interface GetOwnAssistantProfileUseCase {
    AssistantResult get(Long userId);
}
