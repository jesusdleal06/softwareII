package co.edu.unipamplona.villadent.modules.assistants.infrastructure.web;

import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.AssistantResult;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.UpdateOwnAssistantProfileUseCase.ProfileUpdate;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = CentralMapperConfig.class)
public interface AssistantWebMapper {

    @Mapping(target = ".", source = "profile")
    PublicAssistantResponse toPublicResponse(AssistantResult result);

    @Mapping(target = ".", source = "profile")
    @Mapping(target = "fullName", source = "name")
    AssistantProfileResponse toProfileResponse(AssistantResult result);

    ProfileUpdate toCommand(UpdateAssistantProfileRequest request);
}
