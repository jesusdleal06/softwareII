package co.edu.unipamplona.villadent.modules.reminders.infrastructure.link;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.reminders.domain.ports.drivens.ManageLinkBaseProvider;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Builds the manage link from the clinic that owns the appointment: its primary
 * verified domain when it has one, otherwise {@code {slug}.{platform-domain}}.
 *
 * <p>{@code app.manage-link-base} overrides that host only outside production, which
 * keeps the links of the local environment and e2e unchanged. Production always takes
 * the host of the clinic, so the reminder of one clinic never points at another one.
 */
@Component
public class ClinicManageLinkBaseProvider implements ManageLinkBaseProvider {

    private static final String MANAGE_PATH = "/cita/";
    /** Active profiles that mean a real deployment, where the development override is ignored. */
    private static final String[] PRODUCTION_PROFILES = {"production", "prod"};

    private final ClinicRepository clinics;
    private final String overrideBase;
    private final String platformDomain;

    public ClinicManageLinkBaseProvider(
            ClinicRepository clinics,
            Environment environment,
            @Value("${app.manage-link-base:}") String overrideBase,
            @Value("${app.platform.domain:}") String platformDomain) {
        this.clinics = clinics;
        // The override points every clinic at one host, so it would hand clinic B the
        // host of clinic A. It is a development and e2e shim, never a production setting.
        this.overrideBase = environment.matchesProfiles(PRODUCTION_PROFILES) ? "" : overrideBase.trim();
        this.platformDomain = platformDomain.trim();
    }

    @Override
    public String base() {
        if (!overrideBase.isEmpty()) {
            return overrideBase.endsWith("/") ? overrideBase : overrideBase + "/";
        }
        Long clinicId = TenantContext.requireClinicId();
        String host = clinics.findPrimaryDomain(clinicId).orElseGet(() -> slugHost(clinicId));
        return "https://" + host + MANAGE_PATH;
    }

    private String slugHost(Long clinicId) {
        if (platformDomain.isEmpty()) {
            throw new IllegalStateException("La clínica no tiene dominio y falta app.platform.domain.");
        }
        String clinicSlug = clinics.findById(clinicId)
                .map(Clinic::slug)
                .map(value -> value.value())
                .orElseThrow(() -> new IllegalStateException("No se encontró la clínica de la cita."));
        return clinicSlug + "." + platformDomain;
    }
}
