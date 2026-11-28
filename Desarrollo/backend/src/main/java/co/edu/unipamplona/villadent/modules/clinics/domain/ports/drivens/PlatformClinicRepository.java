package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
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

    Optional<String> findVerifiedDomain(long clinicId);

    /** Owner of a domain, verified or not; empty when no clinic registered it. */
    Optional<Long> findDomainOwner(String domain);

    boolean phoneNumberIdInUse(String phoneNumberId, long exceptClinicId);

    /** Creates the clinic, its settings, its schedule and its first auxiliary atomically. */
    Clinic provision(NewClinic clinic);

    void setActive(long clinicId, boolean active);

    /** Marks the previous domains unverified and registers the new one. */
    void setCustomDomain(long clinicId, String domain);

    void saveCredentials(long clinicId, WhatsAppCredentials credentials, Long createdBy);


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
