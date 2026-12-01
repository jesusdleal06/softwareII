package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicLogoUploadException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicLogo;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ReplaceClinicLogoUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicLogoStorage;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Validates the uploaded logo, stores it and saves its URL in the column that
 * already exists. Only {@code logo_url} is written, so the schedule, the
 * reminder times, the privacy policy and the dark logo survive the upload.
 */
public class ReplaceClinicLogoService implements ReplaceClinicLogoUseCase {

    private final ClinicRepository clinics;
    private final ClinicLogoStorage storage;

    public ReplaceClinicLogoService(ClinicRepository clinics, ClinicLogoStorage storage) {
        this.clinics = clinics;
        this.storage = storage;
    }

    @Override
    @Transactional
    public String replace(Long clinicId, byte[] bytes) {
        ClinicLogo logo = ClinicLogo.of(bytes);
        String logoUrl;
        try {
            logoUrl = storage.store(logo.bytes(), logo.contentType());
        } catch (RuntimeException exception) {
            throw new ClinicLogoUploadException(exception);
        }
        clinics.saveLogoUrl(clinicId, logoUrl);
        return logoUrl;
    }

    @Override
    @Transactional
    public void clear(Long clinicId) {
        clinics.saveLogoUrl(clinicId, null);
    }
}
