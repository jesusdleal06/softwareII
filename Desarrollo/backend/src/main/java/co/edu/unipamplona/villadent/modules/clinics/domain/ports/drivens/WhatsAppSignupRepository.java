package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppSignupConnection;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppSignupIntent;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence port for the Embedded Signup flow. It is implemented over the
 * platform datasource because the platform panel and the clinic panel share it.
 */
public interface WhatsAppSignupRepository {

    UUID createIntent(WhatsAppSignupIntent intent);

    Optional<WhatsAppSignupIntent> findIntent(UUID id);

    int countIntents(long clinicId, long userId, Instant since);

    Optional<WhatsAppSignupConnection> findConnection(long clinicId);

    boolean phoneNumberInUse(String phoneNumberId, long exceptClinicId);

    boolean wabaInUse(String wabaId, long exceptClinicId);

    /**
     * Consumes the intent and upserts the connection in one transaction.
     *
     * @throws co.edu.unipamplona.villadent.modules.clinics.domain.error.WhatsAppSignupException
     *         when the intent was already used or the phone/WABA belongs to another clinic.
     */
    void completeIntent(UUID intentId, Instant usedAt, WhatsAppSignupConnection connection, long updatedBy);

    void updateTemplates(long clinicId, String reminderTemplate, String confirmationTemplate,
                         String verificationTemplate, String templateLanguage, String state, long updatedBy);

    Optional<Long> findClinicIdByWabaId(String wabaId);

    void recordAccountState(long clinicId, String state, String reason, Instant now, Long updatedBy);
}
