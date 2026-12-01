package co.edu.unipamplona.villadent.shared.security;

import co.edu.unipamplona.villadent.shared.ratelimit.RateLimitDecision;
import co.edu.unipamplona.villadent.shared.ratelimit.SlidingWindowRateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Brake on the entry points a stranger can call without an account.
 *
 * <p>Every request is counted per {@code (client IP, endpoint family)} in the
 * in-memory counter, so exhausting the quota of one family never blocks another: the
 * booking quota does not block the availability reads a real patient needs, and a
 * flood against the second factor does not block the login with password. The client
 * address comes from {@link ClientIpResolver}, the same resolver the phone verification
 * uses, so every limit honours the configurable
 * {@code app.verification.client-ip-header} proxy header instead of duplicating that
 * logic.
 *
 * <p>Each family carries its own counter window: the two public entry points are per
 * hour, the challenge of the second factor is per minute because guessing a six digit
 * code has to be expensive inside the five minutes the challenge lives.
 *
 * <p>A rejected request gets {@code 429} with the same {@code ProblemDetail} shape
 * every other error of the API uses. A filter runs before the handler mapping, so
 * {@code @RestControllerAdvice} never sees it: the body is written here with the
 * application {@link ObjectMapper}, which is the one that carries the
 * {@code ProblemDetail} mixin.
 */
public class PublicEndpointRateLimitFilter extends OncePerRequestFilter {

    static final String PUBLIC_APPOINTMENTS_PATH = "/api/v1/public/appointments";
    static final String PUBLIC_AVAILABILITY_PATH = "/api/v1/public/availability";
    static final String MFA_CHALLENGE_PATH = "/api/v1/auth/login/mfa";

    static final String RATE_LIMITED = "RATE_LIMITED";
    static final String RATE_LIMITED_DETAIL =
            "Demasiadas solicitudes. Espera un momento e intenta de nuevo.";

    private static final String APPOINTMENTS_FAMILY = "public-appointments";
    private static final String AVAILABILITY_FAMILY = "public-availability";
    private static final String MFA_CHALLENGE_FAMILY = "mfa-challenge";

    /** One rule per rate-limited entry point: its family, method, exact path and quota. */
    private record Rule(
            String family, HttpMethod method, String path, int limit, SlidingWindowRateLimiter limiter) {

        String key(String clientIp) {
            return family + "|" + clientIp;
        }
    }

    private final ClientIpResolver clientIpResolver;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final List<Rule> rules;

    public PublicEndpointRateLimitFilter(
            SlidingWindowRateLimiter publicEndpointRateLimiter,
            SlidingWindowRateLimiter mfaChallengeRateLimiter,
            ClientIpResolver clientIpResolver,
            ObjectMapper objectMapper,
            boolean enabled,
            int appointmentsPerHour,
            int availabilityPerHour,
            int mfaChallengePerMinute) {
        this.clientIpResolver = clientIpResolver;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.rules = List.of(
                new Rule(APPOINTMENTS_FAMILY, HttpMethod.POST, PUBLIC_APPOINTMENTS_PATH,
                        appointmentsPerHour, publicEndpointRateLimiter),
                new Rule(AVAILABILITY_FAMILY, HttpMethod.GET, PUBLIC_AVAILABILITY_PATH,
                        availabilityPerHour, publicEndpointRateLimiter),
                new Rule(MFA_CHALLENGE_FAMILY, HttpMethod.POST, MFA_CHALLENGE_PATH,
                        mfaChallengePerMinute, mfaChallengeRateLimiter));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || ruleFor(request) == null;
    }

    /**
     * The exact path, not a prefix: {@code /api/v1/public/appointments/manage/**} is the
     * patient's own link, guarded by its unguessable token, and must not consume the
     * booking quota; {@code /api/v1/auth/login} stays out of the second factor family,
     * so a password login never eats a code attempt.
     */
    private Rule ruleFor(HttpServletRequest request) {
        String path = request.getRequestURI();
        for (Rule rule : rules) {
            if (rule.path().equals(path) && rule.method().matches(request.getMethod())) {
                return rule;
            }
        }
        return null;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        Rule rule = ruleFor(request);
        if (rule == null) {
            chain.doFilter(request, response);
            return;
        }
        String clientIp = clientIpResolver.resolve(request);
        RateLimitDecision decision = rule.limiter().tryAcquire(rule.key(clientIp), rule.limit());
        if (!decision.allowed()) {
            writeRateLimited(response, decision.retryAfterSeconds());
            return;
        }
        chain.doFilter(request, response);
    }

    private void writeRateLimited(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS, RATE_LIMITED_DETAIL);
        problemDetail.setTitle(RATE_LIMITED);
        problemDetail.setProperty("code", RATE_LIMITED);
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(problemDetail));
    }
}
