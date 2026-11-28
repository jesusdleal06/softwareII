package co.edu.unipamplona.villadent.modules.clinics.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

/** The clinic settings sent by the auxiliary cannot be stored as they are. */
public class InvalidClinicSettingsException extends DomainException {

    public InvalidClinicSettingsException(String detail) {
        super("INVALID_CLINIC_SETTINGS", detail, 400);
    }
}
