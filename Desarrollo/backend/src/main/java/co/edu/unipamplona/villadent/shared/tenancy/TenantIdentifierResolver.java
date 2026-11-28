package co.edu.unipamplona.villadent.shared.tenancy;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.stereotype.Component;

/**
 * Hibernate reads this to fill every {@code @TenantId} column and to filter
 * queries by clinic. Outside a request (seeders, scheduler) it falls back to the
 * default clinic until the scheduler becomes per-clinic (TODO(A10)).
 */
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<Long> {

    @Override
    public Long resolveCurrentTenantIdentifier() {
        return TenantContext.currentClinicId().orElse(TenantContext.DEFAULT_CLINIC_ID);
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }
}
