package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads and writes the platform staff rows ({@code id_clinica IS NULL}) through
 * the platform pool.
 *
 * <p>Row level security filters {@code usuarios} by the clinic of the request, and
 * a platform session has no clinic, so the clinic pool can neither read nor write
 * these rows on purpose (spec section 4.3). Platform administration is the only
 * path allowed to touch them, and it is the only caller of this adapter. The
 * clinic staff users keep using {@link UserPersistenceAdapter}.
 */
@Repository
public class PlatformUserJdbcAdapter {

    private static final String SELECT_PLATFORM_USERS = """
            select u.id_usuario, u.nombre, u.correo, u.password_hash, u.activo, r.nombre_rol,
                   u.correo_verificado_en
              from usuarios u
              join roles r on r.id_rol = u.id_rol
             where u.id_clinica is null
            """;

    private static final String EXISTS_ACTIVE_BY_ROLE = """
            select count(*)
              from usuarios u
              join roles r on r.id_rol = u.id_rol
             where u.id_clinica is null
               and u.activo
               and r.nombre_rol = ?
            """;

    private static final String INSERT = """
            insert into usuarios (nombre, correo, password_hash, id_rol, activo, id_clinica,
                                  correo_verificado_en)
            values (?, ?, ?, (select id_rol from roles where nombre_rol = ?), ?, null, ?)
            returning id_usuario
            """;

    private static final String UPDATE = """
            update usuarios
               set nombre = ?,
                   correo = ?,
                   password_hash = ?,
                   id_rol = (select id_rol from roles where nombre_rol = ?),
                   activo = ?,
                   correo_verificado_en = ?,
                   actualizado_en = now()
             where id_usuario = ?
               and id_clinica is null
            """;

    private final JdbcTemplate platformJdbc;

    public PlatformUserJdbcAdapter(@Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc) {
        this.platformJdbc = platformJdbc;
    }

    public Optional<User> findByEmail(String email) {
        List<User> matches = platformJdbc.query(
                SELECT_PLATFORM_USERS + " and lower(u.correo) = lower(?)",
                (row, rowNumber) -> toDomain(row.getLong(1), row.getString(2), row.getString(3),
                        row.getString(4), row.getBoolean(5), row.getString(6),
                        row.getTimestamp(7) == null ? null : row.getTimestamp(7).toInstant()),
                email);
        return matches.stream().findFirst();
    }

    public Optional<User> findById(Long id) {
        List<User> matches = platformJdbc.query(
                SELECT_PLATFORM_USERS + " and u.id_usuario = ?",
                (row, rowNumber) -> toDomain(row.getLong(1), row.getString(2), row.getString(3),
                        row.getString(4), row.getBoolean(5), row.getString(6),
                        row.getTimestamp(7) == null ? null : row.getTimestamp(7).toInstant()),
                id);
        return matches.stream().findFirst();
    }

    public boolean existsActiveByRole(Role role) {
        Long total = platformJdbc.queryForObject(EXISTS_ACTIVE_BY_ROLE, Long.class, role.name());
        return total != null && total > 0;
    }

    public User save(User user) {
        if (user.id() == null) {
            Long id = platformJdbc.queryForObject(INSERT, Long.class,
                    user.name(), user.email(), user.passwordHash(), user.role().name(), user.isActive(),
                    timestamp(user.emailVerifiedAt()));
            return new User(id, user.name(), user.email(), user.passwordHash(), user.role(), user.isActive(),
                    null, user.emailVerifiedAt());
        }
        platformJdbc.update(UPDATE,
                user.name(), user.email(), user.passwordHash(), user.role().name(), user.isActive(),
                timestamp(user.emailVerifiedAt()), user.id());
        return new User(user.id(), user.name(), user.email(), user.passwordHash(), user.role(), user.isActive(),
                null, user.emailVerifiedAt());
    }

    private static java.sql.Timestamp timestamp(java.time.Instant instant) {
        return instant == null ? null : java.sql.Timestamp.from(instant);
    }

    private static User toDomain(
            long id, String name, String email, String passwordHash, boolean active, String role,
            java.time.Instant emailVerifiedAt) {
        return new User(id, name, email, passwordHash, Role.valueOf(role), active, null, emailVerifiedAt);
    }
}
