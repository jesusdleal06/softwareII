package co.edu.unipamplona.villadent.shared.tenancy;

import java.util.Optional;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.stereotype.Component;

/**
 * Hibernate reads this to fill every {@code @TenantId} column and to filter
 * queries by clinic.
 *
 * <p>An empty context fails closed: it resolves to
 * {@link TenantContext#NO_CLINIC_ID}, which matches no clinic, so work that never
 * selected a clinic can neither read nor write another clinic's rows. Background
 * work (seeders, scheduler) selects each clinic explicitly.
 */
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<Long> {

    @Override
    public Long resolveCurrentTenantIdentifier() {
        Optional<Long> current = TenantContext.currentClinicId();
        if (current.isPresent()) {
            return current.get();
        }
        return TenantContext.NO_CLINIC_ID;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }
}
