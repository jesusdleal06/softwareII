package co.edu.unipamplona.villadent.modules.clinics.application;

import co.edu.unipamplona.villadent.modules.clinics.domain.error.ClinicSlugTakenException;
import co.edu.unipamplona.villadent.modules.clinics.domain.error.InvalidClinicSettingsException;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSlug;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ReminderTimes;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.PlatformClinicSummary;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.ProvisionClinicUseCase;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.PlatformClinicRepository;
import co.edu.unipamplona.villadent.modules.users.domain.model.EmailVerificationPolicy;
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.SendFirstAssistantVerificationUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

/**
 * Creates a clinic with its default settings and its first auxiliary.
 *
 * <p>The password hash reuses the users module rules ({@link User} validates the
 * name and the email, and the platform hasher is the same one the clinic staff
 * registration uses); the whole insert set is one platform transaction.
 *
 * <p>The first auxiliary follows the same email verification rule as the rest of the
 * staff ({@link EmailVerificationPolicy}): it is born pending when a mailbox can write
 * for the new clinic — its own, none yet, or the mailbox of the platform — and verified
 * when there is none, so an account is never created that can neither sign in nor
 * confirm its address. The confirmation link leaves after the clinic has committed, and
 * its token is written under the tenant of the new clinic.
 */
public class ProvisionClinicService implements ProvisionClinicUseCase {

    private static final Set<String> RESERVED_SLUGS = Set.of("admin", "www", "localhost", "api");

    /**
     * The project is national (S1, decision of 2026-11-30): every clinic is Colombian, so
     * the create form no longer asks for the time zone nor the phone prefix and a new
     * clinic is always stored with these two values. The columns stay in the database.
     */
    private static final String NATIONAL_TIME_ZONE = "America/Bogota";
    private static final String NATIONAL_COUNTRY_CODE = "57";

    private final PlatformClinicRepository clinics;
    private final PasswordHasher passwordHasher;
    private final EmailVerificationPolicy verificationPolicy;
    private final SendFirstAssistantVerificationUseCase assistantLink;
    private final Clock clock;

    public ProvisionClinicService(
            PlatformClinicRepository clinics,
            PasswordHasher passwordHasher,
            EmailVerificationPolicy verificationPolicy,
            SendFirstAssistantVerificationUseCase assistantLink,
            Clock clock) {
        this.clinics = clinics;
        this.passwordHasher = passwordHasher;
        this.verificationPolicy = verificationPolicy;
        this.assistantLink = assistantLink;
        this.clock = clock;
    }

    @Override
    public PlatformClinicSummary provision(ProvisionClinicCommand command) {
        ClinicSlug slug = new ClinicSlug(command.slug());
        if (RESERVED_SLUGS.contains(slug.value())) {
            throw new InvalidClinicSettingsException(
                    "El identificador de la clínica está reservado.");
        }
        if (clinics.existsBySlug(slug.value())) {
            throw new ClinicSlugTakenException();
        }
        String assistantEmail = requireEmail(command.assistantEmail());
        String passwordHash = passwordHasher.hash(requirePassword(command.assistantPassword()));
        // The same rule as the rest of the staff: pending only when a mailbox can deliver
        // the link. On the platform panel there is no clinic in the context yet, so the
        // answer comes from the platform mailbox — or from none at all.
        Optional<Instant> verifiedAt = verificationPolicy.emailVerifiedAtForNewAccount();
        User assistant = verifiedAt
                .map(moment -> User.createVerified(
                        command.assistantName(), assistantEmail, passwordHash, Role.AUXILIAR, null, moment))
                .orElseGet(() -> User.createPending(
                        command.assistantName(), assistantEmail, passwordHash, Role.AUXILIAR, null));
        Clinic created = clinics.provision(new PlatformClinicRepository.NewClinic(
                slug.value(),
                requireText(command.name(), "El nombre de la clínica es obligatorio.", 150),
                requireText(command.shortName(), "El nombre corto de la clínica es obligatorio.", 60),
                NATIONAL_TIME_ZONE,
                NATIONAL_COUNTRY_CODE,
                requireText(command.appointmentPrefix(), "El prefijo de la cita es obligatorio.", 6),
                ClinicSchedule.platformDefault(),
                ReminderTimes.defaults(),
                assistant,
                command.createdBy()));
        if (verifiedAt.isEmpty()) {
            // After the commit of the clinic: the token belongs to the new clinic and the
            // link leaves from the mailbox that can write for it.
            assistantLink.sendToFirstAssistant(created.id(), assistantEmail);
        }
        return PlatformClinicSummaries.of(created, null);
    }

    private String requireEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new InvalidClinicSettingsException("El correo del auxiliar es obligatorio.");
        }
        String value = email.trim();
        if (value.length() > 255) {
            throw new InvalidClinicSettingsException(
                    "El correo del auxiliar no puede superar 255 caracteres.");
        }
        return value;
    }

    private String requirePassword(String password) {
        if (password == null || password.isBlank()) {
            throw new InvalidClinicSettingsException("La contraseña del asistente es obligatoria.");
        }
        return password;
    }

    private String requireText(String value, String message, int maxLength) {
        if (value == null || value.isBlank() || value.trim().length() > maxLength) {
            throw new InvalidClinicSettingsException(message);
        }
        return value.trim();
    }
}
