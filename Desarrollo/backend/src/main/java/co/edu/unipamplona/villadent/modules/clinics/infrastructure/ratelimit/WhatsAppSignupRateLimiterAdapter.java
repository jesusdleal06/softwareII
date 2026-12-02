package co.edu.unipamplona.villadent.modules.clinics.infrastructure.ratelimit;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.WhatsAppSignupRateLimiter;
import co.edu.unipamplona.villadent.shared.ratelimit.SlidingWindowRateLimiter;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

@Component
public class WhatsAppSignupRateLimiterAdapter implements WhatsAppSignupRateLimiter {

    static final int INTENTS_PER_HOUR = 5;
    static final int COMPLETIONS_PER_HOUR = 10;

    private final SlidingWindowRateLimiter limiter;

    public WhatsAppSignupRateLimiterAdapter(Clock clock) {
        this.limiter = new SlidingWindowRateLimiter(clock, Duration.ofHours(1));
    }

    @Override
    public boolean allowIntent(long clinicId, long userId) {
        return limiter.tryAcquire("whatsapp-signup-intent:" + clinicId + ":" + userId, INTENTS_PER_HOUR)
                .allowed();
    }

    @Override
    public boolean allowCompletion(long clinicId, long userId) {
        return limiter.tryAcquire(
                "whatsapp-signup-completion:" + clinicId + ":" + userId, COMPLETIONS_PER_HOUR).allowed();
    }
}
