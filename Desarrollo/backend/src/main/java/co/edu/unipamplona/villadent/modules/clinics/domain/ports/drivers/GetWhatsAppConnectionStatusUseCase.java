package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppConnectionStatus;

/** Returns the safe WhatsApp connection status of a clinic. */
public interface GetWhatsAppConnectionStatusUseCase {

    WhatsAppConnectionStatus status(long clinicId);
}
