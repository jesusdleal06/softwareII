package co.edu.unipamplona.villadent.shared.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Behaviour of the in-memory sliding window, with no Spring context: the clock is
 * injected so a test moves the window without waiting an hour.
 */
class SlidingWindowRateLimiterTest {

    private static final Duration WINDOW = Duration.ofHours(1);
    private static final String APPOINTMENTS = "public-appointments|203.0.113.7";
    private static final String AVAILABILITY = "public-availability|203.0.113.7";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-30T15:00:00Z"));

    @Test
    @DisplayName("la ventana deja pasar hasta el límite y rechaza la solicitud siguiente")
    void allowsUpToTheLimitAndRejectsTheNextOne() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock, WINDOW);

        for (int request = 1; request <= 10; request++) {
            assertThat(limiter.tryAcquire(APPOINTMENTS, 10).allowed())
                    .as("request %d of 10", request)
                    .isTrue();
        }

        RateLimitDecision rejected = limiter.tryAcquire(APPOINTMENTS, 10);

        assertThat(rejected.allowed()).isFalse();
        // The oldest counted request is one hour old in exactly one hour.
        assertThat(rejected.retryAfterSeconds()).isEqualTo(3600);
    }

    @Test
    @DisplayName("la ventana vuelve a dejar pasar cuando avanza")
    void allowsAgainWhenTheWindowAdvances() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock, WINDOW);
        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).allowed()).isTrue();
        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).allowed()).isFalse();

        clock.advance(WINDOW);

        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).allowed()).isTrue();
    }

    @Test
    @DisplayName("el rechazo no corre la ventana: el segundo que falta baja con el reloj")
    void aRejectionDoesNotExtendTheWindow() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock, WINDOW);
        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).allowed()).isTrue();

        clock.advance(Duration.ofMinutes(10));
        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).retryAfterSeconds()).isEqualTo(3000);

        clock.advance(Duration.ofMinutes(49));
        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).retryAfterSeconds()).isEqualTo(60);

        clock.advance(Duration.ofSeconds(60));
        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).allowed()).isTrue();
    }

    @Test
    @DisplayName("cada clave tiene su propio contador")
    void eachKeyHasItsOwnCounter() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock, WINDOW);
        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).allowed()).isTrue();

        assertThat(limiter.tryAcquire(APPOINTMENTS, 1).allowed()).isFalse();
        assertThat(limiter.tryAcquire(AVAILABILITY, 1).allowed())
                .as("another endpoint family starts with its own window")
                .isTrue();
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.9", 1).allowed())
                .as("another client IP starts with its own window")
                .isTrue();
    }

    @Test
    @DisplayName("una clave vencida se olvida en vez de quedarse en la tabla")
    void expiredKeysAreForgotten() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock, WINDOW, 3);
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.1", 10).allowed()).isTrue();
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.2", 10).allowed()).isTrue();
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.3", 10).allowed()).isTrue();
        assertThat(limiter.trackedKeys()).isEqualTo(3);

        clock.advance(WINDOW.plusMinutes(1));
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.4", 10).allowed()).isTrue();

        assertThat(limiter.trackedKeys())
                .as("the three expired keys were dropped, not just the eldest, so only the new one is left")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("la tabla no crece sin límite: al llenarse suelta la clave más vieja")
    void theTableNeverGrowsPastItsCap() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock, WINDOW, 3);
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.1", 1).allowed()).isTrue();
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.1", 1).allowed()).isFalse();
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.2", 1).allowed()).isTrue();
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.3", 1).allowed()).isTrue();
        assertThat(limiter.trackedKeys()).isEqualTo(3);

        assertThat(limiter.tryAcquire("public-appointments|198.51.100.4", 1).allowed()).isTrue();

        assertThat(limiter.trackedKeys())
                .as("a new client while the table is full drops the least recently used key")
                .isEqualTo(3);
        assertThat(limiter.tryAcquire("public-appointments|198.51.100.1", 1).allowed())
                .as("a dropped key starts with a fresh window instead of growing the table")
                .isTrue();
    }

    @Test
    @DisplayName("una cuota de cero rechaza desde la primera solicitud")
    void aZeroQuotaRejectsEverything() {
        SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(clock, WINDOW);

        RateLimitDecision rejected = limiter.tryAcquire(APPOINTMENTS, 0);

        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.retryAfterSeconds()).isEqualTo(3600);
        assertThat(limiter.trackedKeys()).isZero();
    }

    /** A clock the test moves by hand, so no assertion waits for real time. */
    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
