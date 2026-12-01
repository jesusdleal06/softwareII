package co.edu.unipamplona.villadent.modules.assistants.infrastructure.config;

import co.edu.unipamplona.villadent.modules.assistants.application.AssistantLifecycleService;
import co.edu.unipamplona.villadent.modules.assistants.application.AssistantProfileService;
import co.edu.unipamplona.villadent.modules.assistants.application.ListActiveAssistantsService;
import co.edu.unipamplona.villadent.modules.assistants.application.RegisterAssistantService;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.ListActiveAssistantsUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.RegisterAssistantUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens.AssistantPhotoStorage;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens.AssistantRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.FindUserUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AssistantConfig {

    @Bean
    public AssistantProfileService assistantProfileService(
            AssistantRepository assistants,
            AssistantPhotoStorage photos,
            FindUserUseCase findUser) {
        return new AssistantProfileService(assistants, photos, findUser);
    }

    @Bean
    public RegisterAssistantUseCase registerAssistantUseCase(AssistantRepository assistants) {
        return new RegisterAssistantService(assistants);
    }

    @Bean
    public ListActiveAssistantsUseCase listActiveAssistantsUseCase(AssistantRepository assistants) {
        return new ListActiveAssistantsService(assistants);
    }

    @Bean
    public AssistantLifecycleService assistantLifecycleService(AssistantRepository assistants) {
        return new AssistantLifecycleService(assistants);
    }
}
