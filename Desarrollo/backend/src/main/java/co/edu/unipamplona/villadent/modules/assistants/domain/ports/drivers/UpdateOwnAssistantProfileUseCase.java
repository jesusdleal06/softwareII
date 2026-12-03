package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

public interface UpdateOwnAssistantProfileUseCase {
    AssistantResult update(Long userId, ProfileUpdate update);

    record ProfileUpdate(String firstName, String secondName, String firstSurname, String secondSurname,
                         String position, String description) {}
}
