package co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens;

import java.util.Optional;

/**
 * Finds the clinic of an incoming WhatsApp event. The only routing key of a
 * webhook is {@code entry[].changes[].value.metadata.phone_number_id}, which each
 * clinic registers next to its WhatsApp credentials (spec 5.6).
 */
public interface ClinicPhoneNumberIndex {

    /**
     * Clinic that owns the phone number id, or empty when no clinic registered it.
     * A missing or unknown id is an ordinary answer, never an error: the caller
     * acknowledges the event and does nothing.
     */
    Optional<Long> clinicIdOf(String phoneNumberId);
}
