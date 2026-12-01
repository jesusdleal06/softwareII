package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicFaviconUploadException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicFavicon;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ReplaceClinicFaviconUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicFaviconStorage;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Validates the uploaded favicon, stores it and saves its URL in its own column.
 * Only {@code favicon_url} is written, so the logo, the colours, the schedule and
 * the reminder times survive the upload.
 */
public class ReplaceClinicFaviconService implements ReplaceClinicFaviconUseCase {

    private final ClinicRepository clinics;
    private final ClinicFaviconStorage storage;

    public ReplaceClinicFaviconService(ClinicRepository clinics, ClinicFaviconStorage storage) {
        this.clinics = clinics;
        this.storage = storage;
    }

    @Override
    @Transactional
    public String replace(Long clinicId, byte[] bytes) {
        ClinicFavicon favicon = ClinicFavicon.of(bytes);
        String faviconUrl;
        try {
            faviconUrl = storage.store(favicon.bytes(), favicon.contentType());
        } catch (RuntimeException exception) {
            throw new ClinicFaviconUploadException(exception);
        }
        clinics.saveFaviconUrl(clinicId, faviconUrl);
        return faviconUrl;
    }

    @Override
    @Transactional
    public void clear(Long clinicId) {
        clinics.saveFaviconUrl(clinicId, null);
    }
}
