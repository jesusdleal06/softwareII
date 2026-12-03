package co.edu.unipamplona.villadent.modules.users.infrastructure.clinics;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.EmailVerificationUrlProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Builds the confirmation link from the site of the account's clinic: its primary verified
 * domain when it has one, otherwise {@code {slug}.{platform-domain}}.
 *
 * <p>{@code app.email.verification-url} overrides that host only outside production, which
 * keeps the local environment and e2e on one reachable address. In production every clinic
 * gets its own host, so the confirmation mail of one clinic never points at another one.
 */
@Component
public class ClinicEmailVerificationUrlProvider implements EmailVerificationUrlProvider {

    private static final String CONFIRMATION_PATH = "/verificar-correo";
    /** Active profiles that mean a real deployment, where the development override is ignored. */
    private static final String[] PRODUCTION_PROFILES = {"production", "prod"};

    private final ClinicRepository clinics;
    private final String overrideUrl;
    private final String platformDomain;

    public ClinicEmailVerificationUrlProvider(
            ClinicRepository clinics,
            Environment environment,
            @Value("${app.email.verification-url:http://localhost:4200/verificar-correo}") String overrideUrl,
            @Value("${app.platform.domain:}") String platformDomain) {
        this.clinics = clinics;
        // The override points every clinic at one host, so it would hand clinic B the site
        // of clinic A. It is a development and e2e shim, never a production setting.
        this.overrideUrl = environment.matchesProfiles(PRODUCTION_PROFILES) ? "" : overrideUrl.trim();
        this.platformDomain = platformDomain.trim();
    }

    @Override
    public String confirmationUrlFor(Long clinicId) {
        if (!overrideUrl.isEmpty()) {
            return overrideUrl;
        }
        if (clinicId == null) {
            throw new IllegalStateException(
                    "La cuenta no tiene clínica y falta app.email.verification-url.");
        }
        String host = clinics.findPrimaryDomain(clinicId).orElseGet(() -> slugHost(clinicId));
        return "https://" + host + CONFIRMATION_PATH;
    }

    private String slugHost(Long clinicId) {
        if (platformDomain.isEmpty()) {
            throw new IllegalStateException(
                    "La clínica no tiene dominio y falta app.platform.domain.");
        }
        String slug = clinics.findById(clinicId)
                .map(Clinic::slug)
                .map(value -> value.value())
                .orElseThrow(() -> new IllegalStateException("No se encontró la clínica de la cuenta."));
        return slug + "." + platformDomain;
    }
}
