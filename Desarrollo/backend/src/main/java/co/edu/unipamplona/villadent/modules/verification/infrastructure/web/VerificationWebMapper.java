package co.edu.unipamplona.villadent.modules.verification.infrastructure.web;

import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ExchangeVerificationTokenUseCase.VerificationTokenResult;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.RequestVerificationCodeUseCase.RequestCodeCommand;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.RequestVerificationCodeUseCase.VerificationChallenge;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = CentralMapperConfig.class)
public interface VerificationWebMapper {

    @Mapping(target = "phone", source = "request.phone")
    @Mapping(target = "clientIp", source = "clientIp")
    RequestCodeCommand toCommand(RequestCodeRequest request, String clientIp);

    @Mapping(target = "verificationId", source = "challenge.verificationId")
    @Mapping(target = "code", source = "challenge.code")
    @Mapping(target = "whatsappUrl", source = "whatsappUrl")
    @Mapping(target = "expiresAt", source = "challenge.expiresAt")
    StartVerificationResponse toResponse(VerificationChallenge challenge, String whatsappUrl);

    VerificationTokenResponse toResponse(VerificationTokenResult result);
}
