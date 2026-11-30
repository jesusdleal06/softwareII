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
 * Brake on the two public entry points a bot can call without an account.
 *
 * <p>Every request is counted per {@code (client IP, endpoint family)} in the
 * in-memory counter, so exhausting the booking quota never blocks the availability
 * reads a real patient needs. The client address comes from {@link ClientIpResolver},
 * the same resolver the phone verification uses, so both limits honour the
 * configurable {@code app.verification.client-ip-header} proxy header instead of
 * duplicating that logic.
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

    static final String RATE_LIMITED = "RATE_LIMITED";
    static final String RATE_LIMITED_DETAIL =
            "Demasiadas solicitudes. Espera un momento e intenta de nuevo.";

    private static final String APPOINTMENTS_FAMILY = "public-appointments";
    private static final String AVAILABILITY_FAMILY = "public-availability";

    /** One rule per rate-limited entry point: its family, method, exact path and hourly quota. */
    private record Rule(String family, HttpMethod method, String path, int limit) {

        String key(String clientIp) {
            return family + "|" + clientIp;
        }
    }

    private final SlidingWindowRateLimiter limiter;
    private final ClientIpResolver clientIpResolver;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final List<Rule> rules;

    public PublicEndpointRateLimitFilter(
            SlidingWindowRateLimiter limiter,
            ClientIpResolver clientIpResolver,
            ObjectMapper objectMapper,
            boolean enabled,
            int appointmentsPerHour,
            int availabilityPerHour) {
        this.limiter = limiter;
        this.clientIpResolver = clientIpResolver;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.rules = List.of(
                new Rule(APPOINTMENTS_FAMILY, HttpMethod.POST, PUBLIC_APPOINTMENTS_PATH, appointmentsPerHour),
                new Rule(AVAILABILITY_FAMILY, HttpMethod.GET, PUBLIC_AVAILABILITY_PATH, availabilityPerHour));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || ruleFor(request) == null;
    }

    /**
     * The exact path, not a prefix: {@code /api/v1/public/appointments/manage/**} is the
     * patient's own link, guarded by its unguessable token, and must not consume the
     * booking quota.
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
        RateLimitDecision decision = limiter.tryAcquire(rule.key(clientIp), rule.limit());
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
