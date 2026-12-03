package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppConnectionStatus;

/** Completes an Embedded Signup intent after Meta returns the assets. */
public interface CompleteWhatsAppEmbeddedSignupUseCase {

    WhatsAppConnectionStatus complete(long clinicId, long userId, Command command);

    record Command(String intentId, String state, String code, String wabaId,
                   String phoneNumberId, String businessId, String pin) {
    }
}
