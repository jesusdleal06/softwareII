package co.edu.unipamplona.villadent.modules.verification.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicWhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.FindClinicBySlugUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.verification.application.VerificationMessageBuilder;
import co.edu.unipamplona.villadent.modules.verification.domain.error.VerificationUnavailableException;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.ExchangeVerificationTokenUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.RequestVerificationCodeUseCase;
import co.edu.unipamplona.villadent.modules.verification.domain.ports.drivers.RequestVerificationCodeUseCase.VerificationChallenge;
import co.edu.unipamplona.villadent.shared.security.ClientIpResolver;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/phone-verifications")
public class PhoneVerificationController {

    private final RequestVerificationCodeUseCase requestCodeUseCase;
    private final ExchangeVerificationTokenUseCase exchangeTokenUseCase;
    private final VerificationWebMapper mapper;
    private final ClientIpResolver clientIpResolver;
    private final GetClinicWhatsAppCredentialsUseCase clinicCredentials;
    private final FindClinicBySlugUseCase clinics;

    public PhoneVerificationController(
            RequestVerificationCodeUseCase requestCodeUseCase,
            ExchangeVerificationTokenUseCase exchangeTokenUseCase,
            VerificationWebMapper mapper,
            ClientIpResolver clientIpResolver,
            GetClinicWhatsAppCredentialsUseCase clinicCredentials,
            FindClinicBySlugUseCase clinics) {
        this.requestCodeUseCase = requestCodeUseCase;
        this.exchangeTokenUseCase = exchangeTokenUseCase;
        this.mapper = mapper;
        this.clientIpResolver = clientIpResolver;
        this.clinicCredentials = clinicCredentials;
        this.clinics = clinics;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StartVerificationResponse requestCode(
            @RequestBody RequestCodeRequest request,
            HttpServletRequest httpRequest) {
        Long clinicId = TenantContext.requireClinicId();
        Clinic clinic = clinics.findById(clinicId).orElseThrow(VerificationUnavailableException::new);
        String businessNumber = businessNumberForClinic(clinicId);
        VerificationChallenge challenge = requestCodeUseCase.request(
                mapper.toCommand(request, clientIpResolver.resolve(httpRequest)));
        String text = VerificationMessageBuilder.whatsAppText(
                clinic.shortName(), clinic.name(), challenge.code());
        return mapper.toResponse(challenge, whatsappUrl(businessNumber, text));
    }

    @PostMapping("/{verificationId}/token")
    public VerificationTokenResponse exchangeToken(@PathVariable String verificationId) {
        return mapper.toResponse(exchangeTokenUseCase.exchange(verificationId));
    }

    private String businessNumberForClinic(Long clinicId) {
        ClinicWhatsAppCredentials clinic = clinicCredentials
                .forClinic(clinicId)
                .orElseThrow(VerificationUnavailableException::new);
        String businessNumber = clinic.businessNumber();
        if (businessNumber == null || businessNumber.isBlank()) {
            throw new VerificationUnavailableException();
        }
        return businessNumber;
    }

    private String whatsappUrl(String businessNumber, String text) {
        return "https://wa.me/" + businessNumber + "?text="
                + URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
