package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppConnectionStatus;

/** Updates the WhatsApp template names without resending the token. */
public interface UpdateWhatsAppTemplatesUseCase {

    WhatsAppConnectionStatus update(long clinicId, long userId, Command command);

    record Command(String reminderTemplate, String confirmationTemplate,
                   String verificationTemplate, String templateLanguage) {
    }
}
