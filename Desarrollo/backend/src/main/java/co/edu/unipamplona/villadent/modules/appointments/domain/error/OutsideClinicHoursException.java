package co.edu.unipamplona.villadent.modules.appointments.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/**
 * The requested time is outside the clinic's opening hours of that day. Nobody took
 * the slot, so it must not answer the conflict message of a taken one.
 */
public class OutsideClinicHoursException extends DomainException {

    public OutsideClinicHoursException(String detail) {
        super("OUTSIDE_CLINIC_HOURS", detail, 409);
    }
}
