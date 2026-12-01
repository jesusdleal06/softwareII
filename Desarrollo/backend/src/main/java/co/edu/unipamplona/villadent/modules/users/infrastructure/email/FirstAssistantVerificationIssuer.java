package co.edu.unipamplona.villadent.modules.users.infrastructure.email;

import co.edu.unipamplona.villadent.modules.users.domain.error.EmailAlreadyVerifiedException;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendEmailVerificationUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendFirstAssistantVerificationUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;

/**
 * Issues the confirmation link of the first auxiliary of a clinic created from the
 * platform panel, under the tenant of that new clinic.
 *
 * <p>Two things make this an adapter and not a use case: the platform request runs with no
 * clinic in the context, and the token row is tenant scoped — Hibernate fills
 * {@code tokens_verificacion_correo.id_clinica} from the clinic of the context. So the work
 * runs with the new clinic selected and the context is restored afterwards. The mail itself
 * is deferred by {@link SendEmailVerificationUseCase} to the commit of the token, so a
 * refused delivery leaves the account pending instead of erasing what the clinic created.
 */
public class FirstAssistantVerificationIssuer implements SendFirstAssistantVerificationUseCase {

    private final UserRepository users;
    private final SendEmailVerificationUseCase verificationLink;

    public FirstAssistantVerificationIssuer(
            UserRepository users, SendEmailVerificationUseCase verificationLink) {
        this.users = users;
        this.verificationLink = verificationLink;
    }

    @Override
    public void sendToFirstAssistant(Long clinicId, String email) {
        TenantContext.callWith(clinicId, () -> {
            User assistant = users.findByClinicAndEmail(clinicId, email)
                    .orElseThrow(() -> new IllegalStateException(
                            "No se encontró el primer auxiliar de la clínica " + clinicId + "."));
            verificationLink.sendTo(assistant);
            return null;
        });
    }

    /**
     * Reissues the link from the platform panel. It is the only way back for a clinic whose
     * assistant lost, never received or let expire its invitation: the staff resend needs a
     * signed-in assistant, and the only assistant of a new clinic is this pending account.
     *
     * <p>The platform panel calls it with the clinic it created, never with an account id: the
     * pending auxiliary is resolved here, so a creation answered with
     * {@code invitationDelivered: false} can be recovered with the {@code id} of the clinic
     * alone. A clinic without any auxiliary answers {@code 404}; a clinic whose auxiliary
     * already confirmed its address answers {@code 409}.
     */
    @Override
    public void resendToPendingAssistant(Long clinicId) {
        TenantContext.callWith(clinicId, () -> {
            User assistant = users.findPendingAssistant(clinicId)
                    .orElseThrow(() -> {
                        if (users.existsAssistant(clinicId)) {
                            throw new EmailAlreadyVerifiedException();
                        }
                        throw new NotFoundException("La clínica todavía no tiene un auxiliar.");
                    });
            verificationLink.sendTo(assistant);
            return null;
        });
    }
}
