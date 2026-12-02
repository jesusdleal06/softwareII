package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.CompleteWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetWhatsAppConnectionStatusUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.StartWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.UpdateWhatsAppTemplatesUseCase;
import co.edu.unipamplona.villadent.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/clinics/{clinicId}/whatsapp")
public class PlatformWhatsAppController {

    private final StartWhatsAppEmbeddedSignupUseCase startUseCase;
    private final CompleteWhatsAppEmbeddedSignupUseCase completeUseCase;
    private final GetWhatsAppConnectionStatusUseCase statusUseCase;
    private final UpdateWhatsAppTemplatesUseCase templatesUseCase;
    private final WhatsAppSignupWebMapper mapper;
    private final CurrentUser currentUser;

    public PlatformWhatsAppController(
            StartWhatsAppEmbeddedSignupUseCase startUseCase,
            CompleteWhatsAppEmbeddedSignupUseCase completeUseCase,
            GetWhatsAppConnectionStatusUseCase statusUseCase,
            UpdateWhatsAppTemplatesUseCase templatesUseCase,
            WhatsAppSignupWebMapper mapper,
            CurrentUser currentUser) {
        this.startUseCase = startUseCase;
        this.completeUseCase = completeUseCase;
        this.statusUseCase = statusUseCase;
        this.templatesUseCase = templatesUseCase;
        this.mapper = mapper;
        this.currentUser = currentUser;
    }

    @PostMapping("/embedded-signup-intents")
    @ResponseStatus(HttpStatus.CREATED)
    public WhatsAppSignupIntentResponse start(@PathVariable long clinicId) {
        return mapper.toIntentResponse(startUseCase.start(clinicId, currentUser.userId()));
    }

    @PostMapping("/embedded-signup-completions")
    public WhatsAppStatusResponse complete(
            @PathVariable long clinicId,
            @Valid @RequestBody WhatsAppSignupCompletionRequest request) {
        return mapper.toStatusResponse(completeUseCase.complete(
                clinicId, currentUser.userId(), mapper.toCompletionCommand(request)));
    }

    @GetMapping
    public WhatsAppStatusResponse status(@PathVariable long clinicId) {
        return mapper.toStatusResponse(statusUseCase.status(clinicId));
    }

    @PutMapping("/templates")
    public WhatsAppStatusResponse templates(
            @PathVariable long clinicId,
            @Valid @RequestBody WhatsAppTemplatesRequest request) {
        return mapper.toStatusResponse(templatesUseCase.update(
                clinicId, currentUser.userId(), mapper.toTemplatesCommand(request)));
    }
}
