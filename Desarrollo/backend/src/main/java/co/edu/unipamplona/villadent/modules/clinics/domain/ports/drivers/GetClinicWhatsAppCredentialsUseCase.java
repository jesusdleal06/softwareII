package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicWhatsAppCredentials;
import java.util.Optional;

/**
 * WhatsApp credentials of a clinic, decrypted and cached. Callers get them per
 * send, so a configuration change must call {@link #invalidate(Long)} afterwards.
 */
public interface GetClinicWhatsAppCredentialsUseCase {

    Optional<ClinicWhatsAppCredentials> forClinic(Long clinicId);

    void invalidate(Long clinicId);
}
