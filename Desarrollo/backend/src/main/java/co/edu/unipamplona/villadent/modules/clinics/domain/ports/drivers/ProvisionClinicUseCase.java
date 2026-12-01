package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers;

public interface ProvisionClinicUseCase {

    ProvisionClinicResult provision(ProvisionClinicCommand command);

    /**
     * The clinic that was created plus whether its invitation actually left.
     *
     * <p>{@code invitationDelivered == false} means «creada, invitación pendiente de
     * reenvío»: the clinic and its pending auxiliary committed, the link did not leave, so
     * the panel can resend it with {@link #clinic() clinic.id()} alone
     * ({@code POST /api/v1/platform/clinics/{id}/assistant/verification}) instead of
     * retrying a creation that would now hit the taken-slug check. It is true when the link
     * left or when no link was needed at all, because then nothing is pending.
     */
    record ProvisionClinicResult(PlatformClinicSummary clinic, boolean invitationDelivered) {
    }

    record ProvisionClinicCommand(
            String slug,
            String name,
            String shortName,
            String appointmentPrefix,
            String assistantName,
            String assistantEmail,
            String assistantPassword,
            Long createdBy) {
    }
}
