package co.edu.unipamplona.villadent.shared.tenancy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * Tags every connection handed out by the application pool with the clinic of the
 * current work, so PostgreSQL row level security filters every statement.
 *
 * <p>The tag is set when the connection is checked out, not when a transaction
 * begins: Spring Data can run a repository query without opening a transaction
 * (a plain derived finder, for example), and such a query would otherwise reach the
 * database with no {@code app.clinic_id} and see zero rows.
 *
 * <p>The value mirrors {@link TenantIdentifierResolver}: the clinic of the request
 * when there is one; an empty value inside a request that resolved no clinic, which
 * the policies read as "no rows" (fail closed); and the default clinic for background
 * work, which has no request and keeps working until the scheduler becomes per-clinic
 * (TODO(A10)).
 */
public final class ClinicScopedDataSource extends DelegatingDataSource {

    private static final String SET_CLINIC = "select set_config('app.clinic_id', ?, false)";
    private static final String NO_CLINIC = "";

    public ClinicScopedDataSource(DataSource targetDataSource) {
        super(targetDataSource);
    }

    @Override
    public Connection getConnection() throws SQLException {
        Connection connection = super.getConnection();
        try {
            applyClinic(connection);
            return connection;
        } catch (SQLException | RuntimeException failure) {
            connection.close();
            throw failure;
        }
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        Connection connection = super.getConnection(username, password);
        try {
            applyClinic(connection);
            return connection;
        } catch (SQLException | RuntimeException failure) {
            connection.close();
            throw failure;
        }
    }

    private static void applyClinic(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_CLINIC)) {
            statement.setString(1, clinicTag());
            statement.execute();
        }
    }

    static String clinicTag() {
        return TenantContext.currentClinicId()
                .map(String::valueOf)
                .orElseGet(() -> TenantContext.isRequestScoped()
                        ? NO_CLINIC
                        : String.valueOf(TenantContext.DEFAULT_CLINIC_ID));
    }
}
