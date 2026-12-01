package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/** The uploaded file is not a JPG, PNG, WebP or ICO, whatever its name says. */
public class InvalidClinicFaviconException extends DomainException {

    public InvalidClinicFaviconException() {
        super("INVALID_CLINIC_FAVICON", "La imagen debe ser JPG, PNG, WebP o ICO.", 400);
    }
}
