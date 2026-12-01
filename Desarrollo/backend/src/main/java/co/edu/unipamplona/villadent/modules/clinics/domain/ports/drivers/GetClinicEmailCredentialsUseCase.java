package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import java.util.Optional;

/**
 * SMTP mailbox of a clinic, decrypted and cached. Callers get it per send, so a
 * configuration change must call {@link #invalidate(Long)} afterwards.
 */
public interface GetClinicEmailCredentialsUseCase {

    Optional<ClinicEmailCredentials> forClinic(Long clinicId);

    void invalidate(Long clinicId);
}
