package co.edu.unipamplona.villadent.modules.appointments.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ManageTokenGenerator;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Resolves the clinic of a manage link directly from the appointment row before
 * the transactional use case starts. It must run before any Hibernate session is
 * opened for the request: the session fixes its tenant on first use, so setting
 * the clinic later would leave the session bound to the fallback clinic.
 *
 * <p>The lookup is a plain JDBC query by token hash without a tenant filter, which
 * is exactly what spec AD3 requires for the manage link; it runs on the platform
 * pool because the application role cannot see another clinic's rows.
 */
@Component
public class ManagedAppointmentClinicResolver {

    private static final String CLINIC_BY_TOKEN =
            "SELECT id_clinica FROM citas WHERE token_gestion_hash = ?";

    private final JdbcTemplate jdbc;
    private final ManageTokenGenerator tokenGenerator;

    public ManagedAppointmentClinicResolver(
            @Qualifier("platformJdbcTemplate") JdbcTemplate jdbc,
            ManageTokenGenerator tokenGenerator) {
        this.jdbc = jdbc;
        this.tokenGenerator = tokenGenerator;
    }

    /** @return the clinic that owns the appointment, or 404 when the token is unknown. */
    public long requireClinic(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new NotFoundException("No se encontró la cita.");
        }
        List<Long> clinicIds = jdbc.query(
                CLINIC_BY_TOKEN,
                (row, rowNumber) -> row.getLong(1),
                tokenGenerator.hash(rawToken));
        if (clinicIds.isEmpty()) {
            throw new NotFoundException("No se encontró la cita.");
        }
        return clinicIds.get(0);
    }
}
