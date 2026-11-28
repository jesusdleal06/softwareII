package co.edu.unipamplona.villadent.shared.tenancy;

import java.util.Optional;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.stereotype.Component;

/**
 * Hibernate reads this to fill every {@code @TenantId} column and to filter
 * queries by clinic.
 *
 * <p>Inside an HTTP request an empty context fails closed: it resolves to
 * {@link TenantContext#NO_CLINIC_ID}, which matches no clinic, so a request whose
 * clinic was never set cannot silently read the default clinic's rows. Background
 * work (seeders, scheduler) has no request attached and keeps the default clinic
 * until the scheduler becomes per-clinic (TODO(A10)); those contexts must select
 * their clinic explicitly.
 */
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<Long> {

    @Override
    public Long resolveCurrentTenantIdentifier() {
        Optional<Long> current = TenantContext.currentClinicId();
        if (current.isPresent()) {
            return current.get();
        }
        if (TenantContext.isRequestScoped()) {
            return TenantContext.NO_CLINIC_ID;
        }
        // TODO(A10): background work must select its clinic explicitly.
        return TenantContext.DEFAULT_CLINIC_ID;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }
}
