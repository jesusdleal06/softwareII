package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

/**
 * Moves a clinic's WhatsApp connection to {@code requiere_reconexion} after Meta
 * rejects the stored credentials with an authentication error.
 */
public interface MarkWhatsAppReconnectionRequiredUseCase {

    void markRequiresReconnection(long clinicId);
}
