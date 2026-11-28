package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/clinic")
public class PublicClinicController {

    private static final String CLINIC_SLUG_HEADER = "X-Clinic-Slug";
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$");

    // TODO(A6): replace the default clinic with the tenant context resolution.
    private static final String DEFAULT_CLINIC_SLUG = "villadent";

    private final GetPublicClinicProfileUseCase getPublicClinicProfile;
    private final ClinicWebMapper mapper;

    public PublicClinicController(
            GetPublicClinicProfileUseCase getPublicClinicProfile,
            ClinicWebMapper mapper) {
        this.getPublicClinicProfile = getPublicClinicProfile;
        this.mapper = mapper;
    }

    @GetMapping
    public PublicClinicResponse getPublicClinic(
            @RequestHeader(value = CLINIC_SLUG_HEADER, required = false) String clinicSlug,
            @RequestHeader(value = HttpHeaders.HOST, required = false) String host) {
        return mapper.toResponse(getPublicClinicProfile.getBySlug(resolveSlug(clinicSlug, host)));
    }

    private String resolveSlug(String clinicSlug, String host) {
        if (clinicSlug != null && !clinicSlug.isBlank()) {
            return clinicSlug.trim().toLowerCase(Locale.ROOT);
        }
        String hostSlug = firstLabel(host);
        if (hostSlug != null) {
            return hostSlug;
        }
        return DEFAULT_CLINIC_SLUG;
    }

    private String firstLabel(String host) {
        if (host == null || host.isBlank()) {
            return null;
        }
        String normalized = host.trim().toLowerCase(Locale.ROOT);
        int portSeparator = normalized.indexOf(':');
        if (portSeparator >= 0) {
            normalized = normalized.substring(0, portSeparator);
        }
        if (normalized.isEmpty()
                || normalized.equals("localhost")
                || normalized.equals("127.0.0.1")) {
            return null;
        }
        int labelSeparator = normalized.indexOf('.');
        String label = labelSeparator >= 0 ? normalized.substring(0, labelSeparator) : normalized;
        return SLUG_PATTERN.matcher(label).matches() ? label : null;
    }
}
