package co.edu.unipamplona.villadent.modules.assistants.application;

import co.edu.unipamplona.villadent.modules.assistants.domain.model.Assistant;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.AssistantResult;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.FindAssistantByUserIdUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.SetAssistantActiveUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.UpdateAssistantIdentityUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens.AssistantRepository;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/**
 * The staff panel drives the assistant profile: it creates it, renames it and switches it
 * on and off together with the account, so a deactivated assistant disappears from the
 * public team exactly like a dentist.
 */
public class AssistantLifecycleService implements FindAssistantByUserIdUseCase, UpdateAssistantIdentityUseCase,
        SetAssistantActiveUseCase {

    private final AssistantRepository assistants;

    public AssistantLifecycleService(AssistantRepository assistants) {
        this.assistants = assistants;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AssistantResult> findByUserId(Long userId) {
        return assistants.findByUserId(userId).map(RegisterAssistantService::toResult);
    }

    @Override
    @Transactional
    public AssistantResult updateIdentity(Long id, String name) {
        Assistant assistant = assistants.findById(id)
                .orElseThrow(() -> new NotFoundException("No se encontró la auxiliar."));
        return RegisterAssistantService.toResult(assistants.save(assistant.changeIdentity(name)));
    }

    @Override
    @Transactional
    public AssistantResult setActive(Long id, boolean active) {
        Assistant assistant = assistants.findById(id)
                .orElseThrow(() -> new NotFoundException("No se encontró la auxiliar."));
        return RegisterAssistantService.toResult(assistants.save(assistant.changeActive(active)));
    }
}
