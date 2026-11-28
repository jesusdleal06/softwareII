package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface ProvisionClinicUseCase {

    PlatformClinicSummary provision(ProvisionClinicCommand command);

    record ProvisionClinicCommand(
            String slug,
            String name,
            String shortName,
            String timeZone,
            String countryCode,
            String appointmentPrefix,
            String assistantName,
            String assistantEmail,
            String assistantPassword,
            Long createdBy) {
    }
}
