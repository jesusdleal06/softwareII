package co.edu.unipamplona.villadent.shared.security;

import co.edu.unipamplona.villadent.shared.ratelimit.SlidingWindowRateLimiter;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * Wires the brake on the public entry points. The limits are per hour per client IP
 * and only cover {@code POST /api/v1/public/appointments} and
 * {@code GET /api/v1/public/availability}.
 */
@Configuration
public class RateLimitConfiguration {

    /**
     * Spring Security's chain runs at -100 and tenancy resolution at -90. The brake runs
     * right after security and before the clinic lookup, so a rejected request never
     * costs a database round trip.
     */
    private static final int RATE_LIMIT_FILTER_ORDER = -95;

    /** Both quotas are per hour, the window of the counter. */
    private static final Duration WINDOW = Duration.ofHours(1);

    @Bean
    public SlidingWindowRateLimiter publicEndpointRateLimiter(Clock clock) {
        return new SlidingWindowRateLimiter(clock, WINDOW);
    }

    @Bean
    public PublicEndpointRateLimitFilter publicEndpointRateLimitFilter(
            SlidingWindowRateLimiter publicEndpointRateLimiter,
            ClientIpResolver clientIpResolver,
            ObjectMapper objectMapper,
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.appointments-per-hour:10}") int appointmentsPerHour,
            @Value("${app.rate-limit.availability-per-hour:120}") int availabilityPerHour) {
        return new PublicEndpointRateLimitFilter(
                publicEndpointRateLimiter,
                clientIpResolver,
                objectMapper,
                enabled,
                appointmentsPerHour,
                availabilityPerHour);
    }

    @Bean
    public FilterRegistrationBean<PublicEndpointRateLimitFilter> publicEndpointRateLimitFilterRegistration(
            PublicEndpointRateLimitFilter filter) {
        FilterRegistrationBean<PublicEndpointRateLimitFilter> registration =
                new FilterRegistrationBean<>(filter);
        registration.setOrder(RATE_LIMIT_FILTER_ORDER);
        return registration;
    }
}
