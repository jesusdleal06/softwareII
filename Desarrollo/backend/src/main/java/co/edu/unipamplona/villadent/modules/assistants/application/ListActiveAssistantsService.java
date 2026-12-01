package co.edu.unipamplona.villadent.modules.assistants.application;

import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.AssistantResult;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.ListActiveAssistantsUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens.AssistantRepository;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

public class ListActiveAssistantsService implements ListActiveAssistantsUseCase {

    private final AssistantRepository assistants;

    public ListActiveAssistantsService(AssistantRepository assistants) {
        this.assistants = assistants;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssistantResult> listActive() {
        return assistants.findAll().stream()
                .filter(assistant -> assistant.isActive())
                .map(RegisterAssistantService::toResult)
                .toList();
    }
}
