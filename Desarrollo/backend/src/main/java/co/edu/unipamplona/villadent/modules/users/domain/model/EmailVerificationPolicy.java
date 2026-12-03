package co.edu.unipamplona.villadent.modules.users.domain.model;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.ClinicMailbox;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * The only place that decides whether a new staff account must confirm its email.
 *
 * <p>The rule is "never lock anyone out of the system": the address is required only
 * when the clinic can actually deliver the link, that is, only when the clinic has an
 * active mailbox. Without a mailbox the account is born verified, because there would
 * be no way for its owner to become verified.
 *
 * <p>Login and resend deliberately do not consult this policy: they read the state of
 * the account, so there is a single path that can stop a sign in and no second one that
 * could block somebody whose clinic lost its mailbox after the account was created.
 */
public final class EmailVerificationPolicy {

    private final ClinicMailbox clinicMailbox;
    private final Clock clock;

    public EmailVerificationPolicy(ClinicMailbox clinicMailbox, Clock clock) {
        this.clinicMailbox = Objects.requireNonNull(clinicMailbox, "clinicMailbox is required");
        this.clock = Objects.requireNonNull(clock, "clock is required");
    }

    /**
     * @return true when the clinic can deliver a confirmation link, so a new or changed
     *     address has to be proven before the next sign in.
     */
    public boolean requiresVerification() {
        return clinicMailbox.hasActiveMailbox();
    }

    /**
     * @return the moment to store on the new account when it is born verified, or empty
     *     when the account must confirm its address before signing in.
     */
    public Optional<Instant> emailVerifiedAtForNewAccount() {
        if (requiresVerification()) {
            return Optional.empty();
        }
        return Optional.of(clock.instant());
    }
}
