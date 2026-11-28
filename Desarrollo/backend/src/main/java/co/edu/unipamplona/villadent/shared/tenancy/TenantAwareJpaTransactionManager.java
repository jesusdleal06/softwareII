package co.edu.unipamplona.villadent.shared.tenancy;

import jakarta.persistence.EntityManagerFactory;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.hibernate.Session;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Runs {@code SELECT set_config('app.clinic_id', ?, true)} at the beginning of
 * every transaction so PostgreSQL RLS policies (task A8) can rely on it.
 */
public class TenantAwareJpaTransactionManager extends JpaTransactionManager {

    private static final String SET_CLINIC = "select set_config('app.clinic_id', ?, true)";

    public TenantAwareJpaTransactionManager(EntityManagerFactory entityManagerFactory) {
        super(entityManagerFactory);
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
        super.doBegin(transaction, definition);
        // Background work (seeders, bootstrap, scheduler) has no request and keeps
        // the default clinic; an HTTP request without a resolved clinic stays
        // fail-closed, which under row level security means zero rows.
        Long clinicId = TenantContext.currentClinicId()
                .orElse(TenantContext.isRequestScoped() ? null : TenantContext.DEFAULT_CLINIC_ID);
        if (clinicId == null) {
            return;
        }
        EntityManagerFactory entityManagerFactory = getEntityManagerFactory();
        if (entityManagerFactory == null) {
            return;
        }
        Object resource = TransactionSynchronizationManager.getResource(entityManagerFactory);
        if (!(resource instanceof EntityManagerHolder holder)) {
            return;
        }
        holder.getEntityManager().unwrap(Session.class).doWork(connection -> applyClinic(connection, clinicId));
    }

    private static void applyClinic(Connection connection, Long clinicId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SET_CLINIC)) {
            statement.setString(1, clinicId.toString());
            statement.execute();
        }
    }
}
