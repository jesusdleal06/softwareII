package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

/** The application password is never part of this response. */
public record ClinicEmailResponse(
        long clinicId,
        String host,
        int port,
        String user,
        String sender,
        String senderName,
        boolean active) {
}
