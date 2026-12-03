package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.WhatsAppSignupException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppConnectionStatus;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppSignupConnection;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.UpdateWhatsAppTemplatesUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRepository;

public final class UpdateWhatsAppTemplatesService implements UpdateWhatsAppTemplatesUseCase {

    private final WhatsAppSignupRepository repository;

    public UpdateWhatsAppTemplatesService(WhatsAppSignupRepository repository) {
        this.repository = repository;
    }

    @Override
    public WhatsAppConnectionStatus update(long clinicId, long userId, Command command) {
        WhatsAppSignupConnection current = repository.findConnection(clinicId)
                .orElseThrow(() -> new WhatsAppSignupException(
                        "WHATSAPP_NOT_CONNECTED",
                        "La clínica no tiene WhatsApp conectado.",
                        409));
        if (command.templateLanguage() == null || command.templateLanguage().isBlank()) {
            throw new WhatsAppSignupException(
                    "VALIDATION_ERROR", "El idioma de las plantillas es obligatorio.", 400);
        }
        String reminder = blankToNull(command.reminderTemplate());
        String confirmation = blankToNull(command.confirmationTemplate());
        String verification = blankToNull(command.verificationTemplate());
        String state = current.state();
        if (state == null || "conectado".equals(state) || "conectado_sin_plantillas".equals(state)) {
            state = reminder != null && confirmation != null && verification != null
                    ? "conectado" : "conectado_sin_plantillas";
        }
        repository.updateTemplates(
                clinicId,
                reminder,
                confirmation,
                verification,
                command.templateLanguage(),
                state,
                userId);
        return repository.findConnection(clinicId)
                .map(WhatsAppConnectionStatus::from)
                .orElseGet(WhatsAppConnectionStatus::none);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
