package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface SaveClinicEmailCredentialsUseCase {

    /** The application password is encrypted at rest and never leaves the application again. */
    ClinicEmailCredentialsResult save(long clinicId, SaveClinicEmailCredentialsCommand command);

    record SaveClinicEmailCredentialsCommand(
            String host,
            Integer port,
            String user,
            String secret,
            String sender,
            String senderName,
            Long createdBy) {
    }

    record ClinicEmailCredentialsResult(
            long clinicId,
            String host,
            int port,
            String user,
            String sender,
            String senderName,
            boolean active) {
    }
}
