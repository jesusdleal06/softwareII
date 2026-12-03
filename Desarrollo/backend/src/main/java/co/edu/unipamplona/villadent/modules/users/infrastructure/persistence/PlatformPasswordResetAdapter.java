package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PasswordUpdate;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PlatformPasswordReset;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.util.OptionalInt;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PlatformPasswordResetAdapter implements PlatformPasswordReset, PasswordUpdate {

    private static final String USER_NOT_FOUND = "No se encontró el usuario.";

    private final JdbcTemplate clinicJdbc;
    private final JdbcTemplate platformJdbc;

    public PlatformPasswordResetAdapter(
            @Qualifier("dataSource") DataSource clinicDataSource,
            @Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc) {
        this.clinicJdbc = new JdbcTemplate(clinicDataSource);
        this.platformJdbc = platformJdbc;
    }

    /**
     * The platform session belongs to no clinic, so the row of the named clinic is reached
     * through the platform pool; the clinic is an argument and the row must exist there,
     * which is what makes a wrong clinic answer 404.
     */
    @Override
    public void applyTemporaryPassword(Long clinicId, Long userId, String passwordHash) {
        if (clinicId == null || update(platformJdbc, clinicId, userId, passwordHash, true, null).isEmpty()) {
            throw new NotFoundException(USER_NOT_FOUND);
        }
    }

    @Override
    public OptionalInt replace(Long clinicId, Long userId, String passwordHash, Integer expectedVersion) {
        if (clinicId == null) {
            return update(platformJdbc, null, userId, passwordHash, false, expectedVersion);
        }
        return TenantContext.callWith(clinicId,
                () -> update(clinicJdbc, clinicId, userId, passwordHash, false, expectedVersion));
    }

    private OptionalInt update(JdbcTemplate jdbc, Long clinicId, Long userId, String passwordHash,
            boolean temporary, Integer expectedVersion) {
        return jdbc.query("""
                update usuarios
                   set password_hash = ?,
                       debe_cambiar_password = ?,
                       version_sesion = version_sesion + 1,
                       actualizado_en = now()
                 where id_usuario = ?
                   and id_clinica is not distinct from cast(? as bigint)
                   and (cast(? as integer) is null or version_sesion = ?)
                returning version_sesion
                """, (result, row) -> result.getInt(1),
                passwordHash, temporary, userId, clinicId, expectedVersion, expectedVersion)
                .stream().mapToInt(Integer::intValue).findFirst();
    }
}
