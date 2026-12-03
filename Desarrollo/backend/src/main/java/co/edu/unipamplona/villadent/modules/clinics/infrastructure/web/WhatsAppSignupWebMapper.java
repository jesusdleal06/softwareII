package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppConnectionStatus;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.CompleteWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.StartWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.UpdateWhatsAppTemplatesUseCase;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import org.mapstruct.Mapper;

@Mapper(config = CentralMapperConfig.class)
public interface WhatsAppSignupWebMapper {

    WhatsAppSignupIntentResponse toIntentResponse(StartWhatsAppEmbeddedSignupUseCase.Result result);

    WhatsAppStatusResponse toStatusResponse(WhatsAppConnectionStatus status);

    CompleteWhatsAppEmbeddedSignupUseCase.Command toCompletionCommand(WhatsAppSignupCompletionRequest request);

    UpdateWhatsAppTemplatesUseCase.Command toTemplatesCommand(WhatsAppTemplatesRequest request);
}
