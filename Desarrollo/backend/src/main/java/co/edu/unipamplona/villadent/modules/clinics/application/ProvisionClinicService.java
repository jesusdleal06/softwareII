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
import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordHasher;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Set;

/**
 * Creates a clinic with its default settings and its first auxiliary.
 *
 * <p>The password hash reuses the users module rules ({@link User} validates the
 * name and the email, and the platform hasher is the same one the clinic staff
 * registration uses); the whole insert set is one platform transaction.
 */
public class ProvisionClinicService implements ProvisionClinicUseCase {

    private static final Set<String> RESERVED_SLUGS = Set.of("admin", "www", "localhost", "api");

    private final PlatformClinicRepository clinics;
    private final PasswordHasher passwordHasher;

    public ProvisionClinicService(PlatformClinicRepository clinics, PasswordHasher passwordHasher) {
        this.clinics = clinics;
        this.passwordHasher = passwordHasher;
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
        User assistant = User.create(
                command.assistantName(),
                requireEmail(command.assistantEmail()),
                passwordHasher.hash(requirePassword(command.assistantPassword())),
                Role.AUXILIAR);
        Clinic created = clinics.provision(new PlatformClinicRepository.NewClinic(
                slug.value(),
                requireText(command.name(), "El nombre de la clínica es obligatorio.", 150),
                requireText(command.shortName(), "El nombre corto de la clínica es obligatorio.", 60),
                requireZone(command.timeZone()),
                requireCountry(command.countryCode()),
                requireText(command.appointmentPrefix(), "El prefijo de la cita es obligatorio.", 6),
                ClinicSchedule.platformDefault(),
                ReminderTimes.defaults(),
                assistant,
                command.createdBy()));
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

    private String requireZone(String timeZone) {
        String value = requireText(timeZone, "La zona horaria de la clínica es obligatoria.", 64);
        try {
            ZoneId.of(value);
        } catch (DateTimeException exception) {
            throw new InvalidClinicSettingsException("La zona horaria no es válida.");
        }
        return value;
    }

    private String requireCountry(String countryCode) {
        String value = requireText(countryCode, "El código de país de la clínica es obligatorio.", 4);
        if (!value.matches("^\\+?\\d{1,4}$")) {
            throw new InvalidClinicSettingsException("El código de país no es válido.");
        }
        return value;
    }

    private String requireText(String value, String message, int maxLength) {
        if (value == null || value.isBlank() || value.trim().length() > maxLength) {
            throw new InvalidClinicSettingsException(message);
        }
        return value.trim();
    }
}
