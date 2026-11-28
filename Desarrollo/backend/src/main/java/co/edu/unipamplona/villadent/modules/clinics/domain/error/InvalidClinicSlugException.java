package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class InvalidClinicSlugException extends DomainException {

    public InvalidClinicSlugException() {
        super("INVALID_CLINIC_SLUG", "El identificador de la clínica no es válido.", 400);
    }
}
