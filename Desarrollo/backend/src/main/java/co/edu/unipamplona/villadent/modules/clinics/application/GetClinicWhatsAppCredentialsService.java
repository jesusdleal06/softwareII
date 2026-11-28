package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicWhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicWhatsAppCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.CredentialCipher;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Decrypts a clinic's WhatsApp credentials once and keeps them in memory until the
 * configuration changes. Senders ask for them on every send, so the cache keeps the
 * cost of the cipher and the query out of the delivery path.
 */
public class GetClinicWhatsAppCredentialsService implements GetClinicWhatsAppCredentialsUseCase {

    private final ClinicRepository clinics;
    private final CredentialCipher cipher;
    private final Map<Long, ClinicWhatsAppCredentials> cache = new ConcurrentHashMap<>();

    public GetClinicWhatsAppCredentialsService(ClinicRepository clinics, CredentialCipher cipher) {
        this.clinics = clinics;
        this.cipher = cipher;
    }

    @Override
    public Optional<ClinicWhatsAppCredentials> forClinic(Long clinicId) {
        if (clinicId == null) {
            return Optional.empty();
        }
        ClinicWhatsAppCredentials cached = cache.get(clinicId);
        if (cached != null) {
            return Optional.of(cached);
        }
        return clinics.findWhatsAppCredentials(clinicId)
                .map(credentials -> decrypt(clinicId, credentials))
                .map(credentials -> {
                    cache.put(clinicId, credentials);
                    return credentials;
                });
    }

    @Override
    public void invalidate(Long clinicId) {
        if (clinicId != null) {
            cache.remove(clinicId);
        }
    }

    private ClinicWhatsAppCredentials decrypt(Long clinicId, WhatsAppCredentials stored) {
        return new ClinicWhatsAppCredentials(
                clinicId,
                stored.phoneNumberId(),
                stored.businessNumber(),
                cipher.decrypt(stored.encryptedToken()),
                stored.reminderTemplate(),
                stored.verificationTemplate(),
                stored.language(),
                stored.active());
    }
}
