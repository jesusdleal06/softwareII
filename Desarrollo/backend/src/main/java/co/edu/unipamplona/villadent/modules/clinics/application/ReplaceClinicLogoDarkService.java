package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicLogoUploadException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicLogo;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ReplaceClinicLogoDarkUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicLogoDarkStorage;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Validates the uploaded dark-theme logo, stores it and saves its URL in its own
 * column. Only {@code logo_oscuro_url} is written, so the light logo, the colours,
 * the schedule and the reminder times survive the upload.
 */
public class ReplaceClinicLogoDarkService implements ReplaceClinicLogoDarkUseCase {

    private final ClinicRepository clinics;
    private final ClinicLogoDarkStorage storage;

    public ReplaceClinicLogoDarkService(ClinicRepository clinics, ClinicLogoDarkStorage storage) {
        this.clinics = clinics;
        this.storage = storage;
    }

    @Override
    @Transactional
    public String replace(Long clinicId, byte[] bytes) {
        ClinicLogo logo = ClinicLogo.of(bytes);
        String logoDarkUrl;
        try {
            logoDarkUrl = storage.store(logo.bytes(), logo.contentType());
        } catch (RuntimeException exception) {
            throw new ClinicLogoUploadException(exception);
        }
        clinics.saveLogoDarkUrl(clinicId, logoDarkUrl);
        return logoDarkUrl;
    }

    @Override
    @Transactional
    public void clear(Long clinicId) {
        clinics.saveLogoDarkUrl(clinicId, null);
    }
}
