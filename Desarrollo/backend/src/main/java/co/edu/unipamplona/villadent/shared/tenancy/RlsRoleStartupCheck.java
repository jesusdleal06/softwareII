package co.edu.unipamplona.villadent.shared.tenancy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;

/**
 * Fails the startup when the two database pools do not match the security
 * model of spec 4.3 and 7.
 *
 * <ul>
 *   <li>The application pool ({@code DB_USER}/{@code DB_PASSWORD}) must connect
 *       as a role that is neither SUPERUSER nor BYPASSRLS. Otherwise every
 *       tenant-scoped query would silently see every clinic.</li>
 *   <li>The platform pool ({@code PLATFORM_DB_USER}/{@code PLATFORM_DB_PASSWORD})
 *       must be able to bypass row level security (BYPASSRLS or SUPERUSER).
 *       Otherwise platform logins, manage links and the scheduler would read no
 *       rows.</li>
 * </ul>
 *
 * <p>Enabled by {@code app.datasource.require-rls-roles=true} (the default). A
 * test may disable it, but production never should: the whole point is to fail
 * loudly instead of running with row level security accidentally off.
 */
public class RlsRoleStartupCheck implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(RlsRoleStartupCheck.class);

    private final DataSource applicationDataSource;
    private final DataSource platformDataSource;
    private final boolean requireRlsRoles;

    public RlsRoleStartupCheck(
            DataSource applicationDataSource, DataSource platformDataSource, boolean requireRlsRoles) {
        this.applicationDataSource = applicationDataSource;
        this.platformDataSource = platformDataSource;
        this.requireRlsRoles = requireRlsRoles;
    }

    @Override
    public void afterPropertiesSet() {
        if (!requireRlsRoles) {
            log.warn("app.datasource.require-rls-roles=false: skipping the database role check. "
                    + "Row level security may be silently disabled.");
            return;
        }

        RoleAttributes application = attributes(applicationDataSource, "DB_USER/DB_PASSWORD");
        if (application.superuser() || application.bypassRls()) {
            throw new IllegalStateException(
                    "La conexión de la aplicación debe usar un rol sin SUPERUSER y sin BYPASSRLS; "
                            + "de lo contrario la seguridad por fila (RLS) quedaría desactivada sin avisar. "
                            + "Configura DB_USER/DB_PASSWORD con agendapro_app. Rol actual: "
                            + application.name());
        }

        RoleAttributes platform = attributes(platformDataSource, "PLATFORM_DB_USER/PLATFORM_DB_PASSWORD");
        if (!platform.superuser() && !platform.bypassRls()) {
            throw new IllegalStateException(
                    "La conexión de plataforma debe usar un rol con BYPASSRLS (o SUPERUSER); "
                            + "de lo contrario los procesos de plataforma no verían ninguna fila. "
                            + "Configura PLATFORM_DB_USER/PLATFORM_DB_PASSWORD con agendapro_platform. Rol actual: "
                            + platform.name());
        }

        log.info("Roles de base de datos verificados: aplicación '{}' (RLS activa) y plataforma '{}' "
                        + "(bypass de RLS).",
                application.name(), platform.name());
    }

    private record RoleAttributes(String name, boolean superuser, boolean bypassRls) {
    }

    private static RoleAttributes attributes(DataSource dataSource, String environmentHint) {
        String sql = "SELECT current_user, r.rolsuper, r.rolbypassrls "
                + "FROM pg_roles r WHERE r.rolname = current_user";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new IllegalStateException(
                        "No se pudo verificar el rol de " + environmentHint + " en pg_roles.");
            }
            return new RoleAttributes(
                    resultSet.getString(1), resultSet.getBoolean(2), resultSet.getBoolean(3));
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "No se pudo verificar el rol de " + environmentHint + " ("
                            + exception.getMessage() + ").",
                    exception);
        }
    }
}
