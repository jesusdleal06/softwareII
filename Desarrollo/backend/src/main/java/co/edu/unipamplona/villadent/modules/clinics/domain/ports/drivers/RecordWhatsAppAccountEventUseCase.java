package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import java.util.Optional;

/**
 * Applies a WhatsApp account level event (account_update) to the clinic that
 * owns the WABA. Unknown WABAs are a no-op.
 */
public interface RecordWhatsAppAccountEventUseCase {

    Optional<Long> record(String wabaId, String event);
}
