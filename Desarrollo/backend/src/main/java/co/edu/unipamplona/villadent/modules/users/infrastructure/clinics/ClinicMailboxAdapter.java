package co.edu.unipamplona.villadent.modules.users.infrastructure.clinics;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.ClinicMailbox;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.springframework.stereotype.Component;

/**
 * Answers the mailbox question of the users module from the effective mailbox of the
 * clinic: its own mailbox when it is active, or the mailbox of the platform when the
 * clinic has none.
 *
 * <p>It is the only bridge between the two modules, it lives in the infrastructure of
 * {@code users} and it talks to the driver port of {@code clinics}: the domain and the
 * application of {@code users} never see the credentials themselves, only this yes/no.
 * The fallback to the platform mailbox is what makes a freshly created clinic able to
 * deliver the confirmation link of its first auxiliary.
 */
@Component
public class ClinicMailboxAdapter implements ClinicMailbox {

    private final EffectiveMailbox mailboxes;

    public ClinicMailboxAdapter(EffectiveMailbox mailboxes) {
        this.mailboxes = mailboxes;
    }

    @Override
    public boolean hasActiveMailbox() {
        // The credentials use case already hides a row the platform turned off, and the
        // effective mailbox falls back to the platform account, so this is true when
        // either mailbox can write.
        return mailboxes.hasMailbox(TenantContext.currentClinicId().orElse(null));
    }
}
