package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/** The uploaded file is not a JPEG, a PNG or a WebP, whatever its name says. */
public class InvalidClinicLogoException extends DomainException {

    public InvalidClinicLogoException() {
        super("INVALID_CLINIC_LOGO", "La imagen debe ser JPG, PNG o WebP.", 400);
    }
}
