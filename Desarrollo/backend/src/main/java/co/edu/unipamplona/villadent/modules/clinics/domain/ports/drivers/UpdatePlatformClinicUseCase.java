package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface UpdatePlatformClinicUseCase {

    PlatformClinicSummary update(long clinicId, UpdatePlatformClinicCommand command);

    /** Exactly one of the two fields is sent. */
    record UpdatePlatformClinicCommand(Boolean active, String customDomain) {
    }
}
