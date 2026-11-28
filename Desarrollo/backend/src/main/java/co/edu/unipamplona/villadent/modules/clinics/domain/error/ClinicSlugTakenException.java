package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class ClinicSlugTakenException extends DomainException {

    public ClinicSlugTakenException() {
        super("CLINIC_SLUG_TAKEN", "Ya existe una clínica con ese identificador.", 409);
    }
}
