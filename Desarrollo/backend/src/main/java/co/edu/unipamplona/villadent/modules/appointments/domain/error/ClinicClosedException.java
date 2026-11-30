package co.edu.unipamplona.villadent.modules.appointments.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * The requested weekday has no clinic shifts at all: the clinic does not open that day.
 * Answering the taken-slot message would blame another patient for a slot that never
 * existed, and the out-of-hours message would name windows of a day that has none.
 */
public class ClinicClosedException extends DomainException {

    public ClinicClosedException(String detail) {
        super("CLINIC_CLOSED", detail, 409);
    }
}
