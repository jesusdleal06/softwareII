package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

public interface ReplaceOwnAssistantPhotoUseCase {
    AssistantResult replace(Long userId, byte[] photo);
}
