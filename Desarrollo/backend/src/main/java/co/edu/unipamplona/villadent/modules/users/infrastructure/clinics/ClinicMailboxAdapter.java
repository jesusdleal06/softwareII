package co.edu.unipamplona.villadent.modules.users.infrastructure.clinics;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.ClinicMailbox;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.springframework.stereotype.Component;

/**
 * Answers the mailbox question of the users module from the clinic email credentials.
 *
 * <p>It is the only bridge between the two modules, it lives in the infrastructure of
 * {@code users} and it talks to the driver port of {@code clinics}: the domain and the
 * application of {@code users} never see the credentials themselves, only this yes/no.
 */
@Component
public class ClinicMailboxAdapter implements ClinicMailbox {

    private final GetClinicEmailCredentialsUseCase mailboxes;

    public ClinicMailboxAdapter(GetClinicEmailCredentialsUseCase mailboxes) {
        this.mailboxes = mailboxes;
    }

    @Override
    public boolean hasActiveMailbox() {
        // The credentials use case already hides a row the platform turned off.
        return TenantContext.currentClinicId().flatMap(mailboxes::forClinic).isPresent();
    }
}
