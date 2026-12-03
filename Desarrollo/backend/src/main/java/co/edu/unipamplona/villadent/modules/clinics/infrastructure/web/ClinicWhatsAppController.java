package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.WhatsAppSignupException;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.CompleteWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetWhatsAppConnectionStatusUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.StartWhatsAppEmbeddedSignupUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.UpdateWhatsAppTemplatesUseCase;
import co.edu.unipamplona.villadent.shared.security.CurrentUser;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clinic/whatsapp")
public class ClinicWhatsAppController {

    private static final String PERMISSION_CODE = "WHATSAPP_PERMISSION_DENIED";
    private static final String PERMISSION_DETAIL =
            "No tienes permiso para conectar el WhatsApp de esta clínica.";

    private final StartWhatsAppEmbeddedSignupUseCase startUseCase;
    private final CompleteWhatsAppEmbeddedSignupUseCase completeUseCase;
    private final GetWhatsAppConnectionStatusUseCase statusUseCase;
    private final UpdateWhatsAppTemplatesUseCase templatesUseCase;
    private final WhatsAppSignupWebMapper mapper;
    private final CurrentUser currentUser;

    public ClinicWhatsAppController(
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
    public WhatsAppSignupIntentResponse start() {
        requireAuxiliar();
        return mapper.toIntentResponse(
                startUseCase.start(TenantContext.requireClinicId(), currentUser.userId()));
    }

    @PostMapping("/embedded-signup-completions")
    public WhatsAppStatusResponse complete(@Valid @RequestBody WhatsAppSignupCompletionRequest request) {
        requireAuxiliar();
        return mapper.toStatusResponse(completeUseCase.complete(
                TenantContext.requireClinicId(), currentUser.userId(), mapper.toCompletionCommand(request)));
    }

    @GetMapping("/status")
    public WhatsAppStatusResponse status() {
        requireAuxiliar();
        return mapper.toStatusResponse(statusUseCase.status(TenantContext.requireClinicId()));
    }

    @PutMapping("/templates")
    public WhatsAppStatusResponse templates(@Valid @RequestBody WhatsAppTemplatesRequest request) {
        requireAuxiliar();
        return mapper.toStatusResponse(templatesUseCase.update(
                TenantContext.requireClinicId(), currentUser.userId(), mapper.toTemplatesCommand(request)));
    }

    private void requireAuxiliar() {
        if (!"AUXILIAR".equals(currentUser.role())) {
            throw new WhatsAppSignupException(PERMISSION_CODE, PERMISSION_DETAIL, 403);
        }
    }
}
