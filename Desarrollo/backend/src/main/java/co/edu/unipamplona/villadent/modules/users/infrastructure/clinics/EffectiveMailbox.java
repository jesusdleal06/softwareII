package co.edu.unipamplona.villadent.modules.users.infrastructure.clinics;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicEmailCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetClinicEmailCredentialsUseCase;
import co.edu.unipamplona.villadent.shared.email.EmailMailbox;
import co.edu.unipamplona.villadent.shared.email.PlatformMailbox;
import java.util.Optional;

/**
 * The one place that decides which mailbox writes a mail for a clinic.
 *
 * <p>The rule, in that order: the mailbox of the clinic when it is active; otherwise the
 * mailbox of the platform, the account of the SaaS, when it is configured; otherwise
 * there is no mailbox. The first auxiliary of a clinic created from the administrator
 * panel needs exactly this fallback: the clinic was just created and has no mailbox of
 * its own, so its confirmation link has to leave from the platform account.
 *
 * <p>Two consumers share it: {@link ClinicMailboxAdapter}, which answers whether an
 * account must confirm its address, and the sender of the confirmation link. Neither of
 * them repeats the order.
 */
public class EffectiveMailbox {

    private final GetClinicEmailCredentialsUseCase clinicMailboxes;
    private final PlatformMailbox platformMailbox;

    public EffectiveMailbox(
            GetClinicEmailCredentialsUseCase clinicMailboxes, PlatformMailbox platformMailbox) {
        this.clinicMailboxes = clinicMailboxes;
        this.platformMailbox = platformMailbox;
    }

    /**
     * @param clinicId the clinic of the work, or null when the work has no clinic (the
     *     platform panel creating a clinic, for example): only the platform mailbox can
     *     answer then.
     */
    public Optional<EmailMailbox> forClinic(Long clinicId) {
        return clinicMailboxes.forClinic(clinicId)
                .filter(ClinicEmailCredentials::active)
                .map(EffectiveMailbox::ofClinic)
                .or(() -> platformMailbox.mailbox());
    }

    /** Whether any mailbox can write for that clinic today. */
    public boolean hasMailbox(Long clinicId) {
        return forClinic(clinicId).isPresent();
    }

    private static EmailMailbox ofClinic(ClinicEmailCredentials credentials) {
        return new EmailMailbox(
                credentials.host(),
                credentials.port(),
                credentials.user(),
                credentials.secret(),
                credentials.sender(),
                credentials.senderName());
    }
}
