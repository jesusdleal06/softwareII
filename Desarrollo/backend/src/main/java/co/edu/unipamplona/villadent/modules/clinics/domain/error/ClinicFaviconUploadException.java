package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class ClinicFaviconUploadException extends DomainException {

    public ClinicFaviconUploadException(Throwable cause) {
        super("CLINIC_FAVICON_UPLOAD_FAILED", "No pudimos subir la imagen. Intenta de nuevo.", 502, cause);
    }
}
