package co.edu.unipamplona.villadent.modules.verification.domain.ports.drivens;

/**
 * Implemented by the appointments module. Asked only once the phone is verified, so the
 * answer never reveals to a stranger whether a number belongs to a patient (CP-RF07-06).
 */
public interface ActiveAppointmentLookup {

    /** True when the patient with this phone has an active appointment from today on. */
    boolean hasActiveAppointment(String phone);
}
