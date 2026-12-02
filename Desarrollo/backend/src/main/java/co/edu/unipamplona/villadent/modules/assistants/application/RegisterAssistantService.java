package co.edu.unipamplona.villadent.modules.assistants.application;

import co.edu.unipamplona.villadent.modules.assistants.domain.model.Assistant;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.AssistantResult;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.RegisterAssistantUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens.AssistantRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the profile of an assistant account from the name of the account, the way the
 * staff panel expects it: adding an auxiliar also gives her a profile, inside the same
 * transaction, and never a dentist record. Registering twice keeps a single profile.
 */
public class RegisterAssistantService implements RegisterAssistantUseCase {

    private final AssistantRepository assistants;

    public RegisterAssistantService(AssistantRepository assistants) {
        this.assistants = assistants;
    }

    @Override
    @Transactional
    public AssistantResult register(RegisterAssistantCommand command) {
        if (command.userId() != null) {
            var existing = assistants.findByUserId(command.userId());
            if (existing.isPresent()) {
                return toResult(existing.get());
            }
        }
        return toResult(assistants.save(Assistant.create(command.name(), command.userId())));
    }

    static AssistantResult toResult(Assistant assistant) {
        return new AssistantResult(
                assistant.id(),
                assistant.name(),
                assistant.userId(),
                assistant.isActive(),
                assistant.profile());
    }
}
