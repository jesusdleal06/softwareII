package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class ClinicNotFoundException extends DomainException {

    public ClinicNotFoundException() {
        super("clinic_not_found", "No se encontró la clínica.", 404);
    }
}
