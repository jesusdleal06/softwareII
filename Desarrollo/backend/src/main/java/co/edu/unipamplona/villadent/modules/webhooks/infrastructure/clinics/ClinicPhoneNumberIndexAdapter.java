package co.edu.unipamplona.villadent.modules.webhooks.infrastructure.clinics;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.WhatsAppCredentials;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.webhooks.domain.ports.drivens.ClinicPhoneNumberIndex;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Resolves the clinic of a webhook with the public read port of the clinics
 * module, {@link ClinicRepository#findWhatsAppCredentials(Long)}.
 *
 * <p>{@code credenciales_whatsapp} is protected by row level security, so each
 * clinic is read inside its own tenant scope: a webhook arrives without a clinic
 * (spec 5.2) and no single request may see every clinic's row at once. The
 * previous clinic of the thread is restored by {@link TenantContext#callWith}.
 *
 * <p>Read only: the routing key belongs to the clinics module, and this adapter
 * must not write it. The lookup asks one clinic at a time until it finds the
 * owner; if clinics ever number in the thousands the port should be replaced by
 * a {@code findClinicIdByPhoneNumberId} query in the clinics module.
 */
@Component
public class ClinicPhoneNumberIndexAdapter implements ClinicPhoneNumberIndex {

    private final ClinicRepository clinics;

    public ClinicPhoneNumberIndexAdapter(ClinicRepository clinics) {
        this.clinics = clinics;
    }

    @Override
    public Optional<Long> clinicIdOf(String phoneNumberId) {
        if (phoneNumberId == null || phoneNumberId.isBlank()) {
            return Optional.empty();
        }
        String wanted = phoneNumberId.trim();
        for (Clinic clinic : clinics.findAllActive()) {
            Optional<WhatsAppCredentials> credentials = TenantContext.callWith(
                    clinic.id(), () -> clinics.findWhatsAppCredentials(clinic.id()));
            if (credentials.isPresent() && wanted.equals(credentials.get().phoneNumberId())) {
                return Optional.of(clinic.id());
            }
        }
        return Optional.empty();
    }
}
