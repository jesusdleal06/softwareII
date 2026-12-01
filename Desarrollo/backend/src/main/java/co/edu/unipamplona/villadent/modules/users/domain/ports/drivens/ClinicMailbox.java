package co.edu.unipamplona.villadent.modules.users.domain.ports.drivens;

/**
 * Whether the clinic of the current work has a usable mailbox.
 *
 * <p>The users module owns this port instead of reading the infrastructure of the
 * clinics module: the adapter answers from the clinic email credentials use case, and
 * this interface keeps the question — "can this clinic send mail?" — inside the module
 * that needs it.
 */
public interface ClinicMailbox {

    /** @return true when the current clinic has an active SMTP mailbox. */
    boolean hasActiveMailbox();
}
