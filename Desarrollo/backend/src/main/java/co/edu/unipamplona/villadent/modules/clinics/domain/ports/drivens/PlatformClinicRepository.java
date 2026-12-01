package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.EmailCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ReminderTimes;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import java.util.List;
import java.util.Optional;

/**
 * Platform administration. Every method runs outside row level security, through
 * the platform pool: a platform session has no clinic, so the clinic pool would
 * see (and write) nothing.
 */
public interface PlatformClinicRepository {

    List<Clinic> findAll();

    java.util.Optional<Clinic> findById(long clinicId);

    boolean existsBySlug(String slug);

    /** The current verified domain of the clinic; a released claim never counts. */
    Optional<String> findVerifiedDomain(long clinicId);

    /**
     * Current owner of a domain, verified or not. Empty when no clinic holds it now,
     * which includes a domain whose claim was released: its history stays, but it no
     * longer blocks a new claim.
     */
    Optional<Long> findDomainOwner(String domain);

    boolean phoneNumberIdInUse(String phoneNumberId, long exceptClinicId);

    /** Creates the clinic, its settings, its schedule and its first auxiliary atomically. */
    Clinic provision(NewClinic clinic);

    void setActive(long clinicId, boolean active);

    /**
     * Marks the previous domains unverified and claims the new one. A domain that was
     * released before is claimed unverified: it needs a fresh verification before it
     * serves traffic again. Throws {@code CLINIC_DOMAIN_TAKEN} when another clinic's
     * current claim wins the race.
     */
    void setCustomDomain(long clinicId, String domain);

    /**
     * Releases the claim the clinic holds today, keeping the row as history. Returns
     * false when the clinic no longer holds the domain, so a stale release changes
     * nothing.
     */
    boolean releaseDomain(long clinicId, String domain, long releasedBy);

    void saveCredentials(long clinicId, WhatsAppCredentials credentials, Long createdBy);

    /**
     * Inserts or replaces the SMTP mailbox of the clinic. There is no uniqueness check to
     * make: two clinics may share provider, host and user, so the clinic is the only key.
     */
    void saveEmailCredentials(long clinicId, EmailCredentials credentials, Long createdBy);


    record NewClinic(
            String slug,
            String name,
            String shortName,
            String timeZone,
            String countryCode,
            String appointmentPrefix,
            ClinicSchedule schedule,
            ReminderTimes reminderTimes,
            User firstAssistant,
            Long createdBy) {
    }
}
