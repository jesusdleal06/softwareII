package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

public interface UpdateAssistantIdentityUseCase {
    AssistantResult updateIdentity(Long id, String name);
}
