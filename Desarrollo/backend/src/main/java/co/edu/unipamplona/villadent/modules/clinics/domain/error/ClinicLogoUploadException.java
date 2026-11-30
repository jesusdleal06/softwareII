package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class ClinicLogoUploadException extends DomainException {

    public ClinicLogoUploadException(Throwable cause) {
        super("CLINIC_LOGO_UPLOAD_FAILED", "No pudimos subir la imagen. Intenta de nuevo.", 502, cause);
    }
}
