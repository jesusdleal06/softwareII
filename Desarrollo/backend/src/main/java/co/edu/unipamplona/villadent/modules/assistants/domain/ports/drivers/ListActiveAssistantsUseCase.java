package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers;

import java.util.List;

public interface ListActiveAssistantsUseCase {

    List<AssistantResult> listActive();
}
