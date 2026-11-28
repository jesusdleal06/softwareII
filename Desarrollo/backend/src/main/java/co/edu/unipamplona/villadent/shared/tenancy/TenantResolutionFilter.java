package co.edu.unipamplona.villadent.shared.tenancy;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.Clinic;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.FindClinicBySlugUseCase;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Resolves and scopes the clinic of every request before it reaches a
 * transaction. Staff requests take the clinic from their JWT; public requests
 * from X-Clinic-Slug or the Host header. The context is always cleared.
 */
public class TenantResolutionFilter extends OncePerRequestFilter {

    public static final String CLINIC_SLUG_HEADER = "X-Clinic-Slug";
    /** Local development fallback only; production hosts resolve through dominios_clinica. */
    public static final String DEFAULT_CLINIC_SLUG = "villadent";
    private static final String PLATFORM_PREFIX = "/api/v1/platform/";
    private static final String MANAGE_LINK_PREFIX = "/api/v1/public/appointments/manage/";

    private final FindClinicBySlugUseCase findClinicBySlug;

    public TenantResolutionFilter(FindClinicBySlugUseCase findClinicBySlug) {
        this.findClinicBySlug = findClinicBySlug;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/error") || path.startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        try {
            TenantContext.beginRequest();
            if (resolve(request, response)) {
                chain.doFilter(request, response);
            }
        } finally {
            TenantContext.clear();
            TenantContext.endRequest();
        }
    }

    private boolean resolve(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getRequestURI();
        Optional<Jwt> jwt = currentJwt();
        if (jwt.isPresent()) {
            if (path.startsWith(PLATFORM_PREFIX)) {
                TenantContext.set(null);
                return true;
            }
            Long jwtClinicId = clinicClaim(jwt.get());
            String slug = request.getHeader(CLINIC_SLUG_HEADER);
            if (slug != null && !slug.isBlank()) {
                Optional<Clinic> headerClinic = clinicFromSlugHeader(request);
                if (headerClinic.isEmpty() || jwtClinicId == null
                        || !jwtClinicId.equals(headerClinic.get().id())) {
                    return forbidden(response);
                }
                TenantContext.set(headerClinic.get().id());
                return true;
            }
            Optional<Clinic> hostClinic = clinicFromHost(request);
            if (hostClinic.isPresent() && jwtClinicId != null
                    && !jwtClinicId.equals(hostClinic.get().id())) {
                return forbidden(response);
            }
            TenantContext.set(jwtClinicId);
            return true;
        }

        // Public or unauthenticated request.
        if (path.startsWith(MANAGE_LINK_PREFIX)) {
            // The manage link resolves its clinic from the appointment row (A6).
            TenantContext.set(null);
            return true;
        }
        Optional<Clinic> clinic = resolvePublicClinic(request);
        if (clinic.isEmpty()) {
            writeProblem(response, 404, "clinic_not_found", "No se encontró la clínica.");
            return false;
        }
        if (!clinic.get().active()) {
            writeProblem(response, 404, "clinic_not_found", "No se encontró la clínica.");
            return false;
        }
        TenantContext.set(clinic.get().id());
        return true;
    }

    private Optional<Clinic> resolvePublicClinic(HttpServletRequest request) {
        String headerSlug = request.getHeader(CLINIC_SLUG_HEADER);
        if (headerSlug != null && !headerSlug.isBlank()) {
            // An explicit, unknown slug is a 404; it never falls back to the default clinic.
            return clinicFromSlugHeader(request);
        }
        if (normalizedHost(request.getHeader(HttpHeaders.HOST)) != null) {
            // A public host that resolves to no clinic is a 404, never the default clinic.
            return clinicFromHost(request);
        }
        return findClinicBySlug.findBySlug(DEFAULT_CLINIC_SLUG);
    }

    /**
     * Resolves a known clinic from the request Host (verified domain or
     * {@code {slug}.{platform-domain}}). An unknown host yields empty.
     */
    private Optional<Clinic> clinicFromHost(HttpServletRequest request) {
        String host = normalizedHost(request.getHeader(HttpHeaders.HOST));
        if (host == null) {
            return Optional.empty();
        }
        try {
            Optional<Clinic> byDomain = findClinicBySlug.findByDomain(host);
            if (byDomain.isPresent()) {
                return byDomain;
            }
            String label = firstLabel(host);
            return label == null ? Optional.empty() : findClinicBySlug.findBySlug(label);
        } catch (RuntimeException invalidHost) {
            return Optional.empty();
        }
    }

    private String firstLabel(String host) {
        String label = host.contains(".") ? host.substring(0, host.indexOf('.')) : host;
        return label.isBlank() ? null : label;
    }

    private Optional<Clinic> clinicFromSlugHeader(HttpServletRequest request) {
        String slug = request.getHeader(CLINIC_SLUG_HEADER);
        if (slug == null || slug.isBlank()) {
            return Optional.empty();
        }
        try {
            return findClinicBySlug.findBySlug(slug.trim().toLowerCase(Locale.ROOT));
        } catch (RuntimeException invalidSlug) {
            return Optional.empty();
        }
    }

    private String normalizedHost(String host) {
        if (host == null || host.isBlank()) {
            return null;
        }
        String normalized = host.trim().toLowerCase(Locale.ROOT);
        int portSeparator = normalized.indexOf(':');
        if (portSeparator >= 0) {
            normalized = normalized.substring(0, portSeparator);
        }
        if (normalized.isEmpty() || normalized.equals("localhost") || normalized.equals("127.0.0.1")) {
            return null;
        }
        return normalized;
    }

    private Optional<Jwt> currentJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token && token.getPrincipal() instanceof Jwt jwt) {
            return Optional.of(jwt);
        }
        return Optional.empty();
    }

    private Long clinicClaim(Jwt jwt) {
        Object claim = jwt.getClaim("clinicId");
        return claim instanceof Number number ? number.longValue() : null;
    }

    private boolean forbidden(HttpServletResponse response) throws IOException {
        writeProblem(response, 403, "forbidden", "No puedes acceder a otra clínica.");
        return false;
    }

    private void writeProblem(HttpServletResponse response, int status, String code, String detail)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String body = """
                {"type":"about:blank","title":"%s","status":%d,"detail":"%s","code":"%s"}"""
                .formatted(code.toUpperCase(Locale.ROOT), status, detail, code);
        response.getWriter().write(body);
    }
}
