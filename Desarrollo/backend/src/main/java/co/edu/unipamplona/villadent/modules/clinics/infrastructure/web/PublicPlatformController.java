package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Publishes the platform hosts the API routes by ({@code TenantResolutionFilter#isPlatformHost})
 * so the frontend does not hardcode them: a deployment that changes
 * {@code app.platform.domain} would otherwise keep the panel reachable on the API and
 * unreachable in the browser, because the client still compared against the old domain.
 *
 * <p>Public and read-only by design: the value is not a secret, the login page needs it
 * before any session exists, and it holds no tenant data.
 */
@RestController
@RequestMapping("/api/v1/public/platform")
public class PublicPlatformController {

    /** Same default as {@code application.properties}; a blank property must not empty the payload. */
    static final String DEFAULT_PLATFORM_DOMAIN = "agendapro.co";

    private final String platformDomain;
    private final String platformAdminDomain;

    public PublicPlatformController(
            @Value("${app.platform.domain:}") String platformDomain,
            @Value("${app.platform.admin-domain:}") String platformAdminDomain) {
        this.platformDomain = normalize(platformDomain, DEFAULT_PLATFORM_DOMAIN);
        // `application.properties` derives admin.domain from the platform domain; the
        // fallback repeats that derivation for a blank variable, so both fields stay
        // consistent even when the property is cleared.
        this.platformAdminDomain = normalize(platformAdminDomain, "admin." + this.platformDomain);
    }

    @GetMapping
    public PlatformDomainResponse getPlatformDomains() {
        return new PlatformDomainResponse(platformDomain, platformAdminDomain);
    }

    /**
     * The normalization {@code ReservedHosts#normalize} applies — trim, lower case, cut
     * at the port, blanks dropped — so the client compares normalized hosts against
     * values that are already normalized.
     */
    private static String normalize(String configuredHost, String fallback) {
        if (configuredHost == null) {
            return fallback;
        }
        String normalized = configuredHost.trim().toLowerCase(Locale.ROOT);
        int portSeparator = normalized.indexOf(':');
        if (portSeparator >= 0) {
            normalized = normalized.substring(0, portSeparator);
        }
        return normalized.isEmpty() ? fallback : normalized;
    }
}
