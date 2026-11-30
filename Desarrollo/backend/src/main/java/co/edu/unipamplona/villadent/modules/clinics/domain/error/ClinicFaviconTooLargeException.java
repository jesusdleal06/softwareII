package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class ClinicFaviconTooLargeException extends DomainException {

    public ClinicFaviconTooLargeException() {
        super("CLINIC_FAVICON_TOO_LARGE", "La imagen no puede superar 1 MB.", 400);
    }
}
