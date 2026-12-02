package co.edu.unipamplona.villadent.modules.assistants.infrastructure.web;

import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.ListActiveAssistantsUseCase;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public team: only active assistants, never their linked staff user. */
@RestController
@RequestMapping("/api/v1/public/assistants")
public class PublicAssistantController {

    private final ListActiveAssistantsUseCase listActiveAssistantsUseCase;
    private final AssistantWebMapper mapper;

    public PublicAssistantController(
            ListActiveAssistantsUseCase listActiveAssistantsUseCase,
            AssistantWebMapper mapper) {
        this.listActiveAssistantsUseCase = listActiveAssistantsUseCase;
        this.mapper = mapper;
    }

    @GetMapping
    public List<PublicAssistantResponse> list() {
        return listActiveAssistantsUseCase.listActive().stream()
                .map(mapper::toPublicResponse)
                .toList();
    }
}
