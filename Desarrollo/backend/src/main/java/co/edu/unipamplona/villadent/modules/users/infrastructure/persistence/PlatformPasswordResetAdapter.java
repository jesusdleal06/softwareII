package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.PlatformPasswordReset;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PlatformPasswordResetAdapter implements PlatformPasswordReset {

    private static final String USER_NOT_FOUND = "No se encontró el usuario.";

    private final JdbcTemplate platformJdbc;

    public PlatformPasswordResetAdapter(
            @Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc) {
        this.platformJdbc = platformJdbc;
    }

    /**
     * The platform session belongs to no clinic, so the row of the named clinic is reached
     * through the platform pool; the clinic is an argument and the row must exist there,
     * which is what makes a wrong clinic answer 404.
     */
    @Override
    public void applyTemporaryPassword(Long clinicId, Long userId, String passwordHash) {
        int rows = platformJdbc.update("""
                update usuarios
                   set password_hash = ?,
                       debe_cambiar_password = true,
                       actualizado_en = now()
                 where id_usuario = ?
                   and id_clinica = ?
                """, passwordHash, userId, clinicId);
        if (rows != 1) {
            throw new NotFoundException(USER_NOT_FOUND);
        }
    }
}
