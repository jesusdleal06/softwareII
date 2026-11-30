package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class ClinicLogoTooLargeException extends DomainException {

    public ClinicLogoTooLargeException() {
        super("CLINIC_LOGO_TOO_LARGE", "La imagen no puede superar 5 MB.", 400);
    }
}
