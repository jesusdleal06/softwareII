package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

/**
 * Creates the profile of an assistant account from the name of the account. It is
 * idempotent: registering the profile of an account that already has one returns it
 * unchanged instead of creating a second row.
 */
public interface RegisterAssistantUseCase {

    AssistantResult register(RegisterAssistantCommand command);

    record RegisterAssistantCommand(String name, Long userId) {
    }
}
