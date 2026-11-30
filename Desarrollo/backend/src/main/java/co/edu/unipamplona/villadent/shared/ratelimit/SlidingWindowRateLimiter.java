package co.edu.unipamplona.villadent.shared.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Sliding-window request counter kept in memory, per application instance.
 *
 * <p>The state lives in the heap of the process on purpose: the public availability
 * endpoint is read often enough that counting it in PostgreSQL would add a write to
 * every public request, and the API deployment runs a single instance. A multi
 * instance deployment would multiply every limit by the number of instances, and a
 * restart resets every window.
 *
 * <p>Memory is bounded on both axes. Each key remembers at most {@code limit}
 * timestamps (the current window), because older ones are dropped as they slide out.
 * The table remembers at most {@link #DEFAULT_MAX_TRACKED_KEYS} keys: a key whose
 * window fully expired is purged as soon as the table is full, and if nothing
 * expired the least recently used key is dropped, so a key that comes back starts
 * with a fresh window instead of growing the table. A dropped key can therefore see
 * its quota reset early, which is the price of never keeping an unbounded table of
 * client addresses.
 */
public final class SlidingWindowRateLimiter {

    /**
     * Cap on tracked keys. With the default quotas a key holds at most 120 timestamps,
     * so the whole table stays in the low tens of megabytes even under an address
     * flood, instead of growing with every address ever seen.
     */
    public static final int DEFAULT_MAX_TRACKED_KEYS = 5_000;

    private final Clock clock;
    private final Duration window;
    private final int maxTrackedKeys;
    /** Access order, so the eldest entry is the least recently used key. */
    private final Map<String, Deque<Long>> windows = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Deque<Long>> eldest) {
            return size() > maxTrackedKeys;
        }
    };

    public SlidingWindowRateLimiter(Clock clock, Duration window) {
        this(clock, window, DEFAULT_MAX_TRACKED_KEYS);
    }

    SlidingWindowRateLimiter(Clock clock, Duration window, int maxTrackedKeys) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.window = Objects.requireNonNull(window, "window");
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("The rate limit window must be positive.");
        }
        if (maxTrackedKeys < 1) {
            throw new IllegalArgumentException("The rate limit table keeps at least one key.");
        }
        this.maxTrackedKeys = maxTrackedKeys;
    }

    /**
     * Counts one request for {@code key} if its last {@code limit} requests within the
     * window allow it.
     *
     * @param key the counted client and endpoint family; each key has its own window
     * @param limit how many requests the key may make inside one window
     */
    public synchronized RateLimitDecision tryAcquire(String key, int limit) {
        Objects.requireNonNull(key, "key");
        long now = clock.millis();
        long windowMillis = window.toMillis();
        if (limit < 1) {
            // A quota of zero rejects without tracking anything, so it costs no memory.
            return RateLimitDecision.deny(secondsUntil(now + windowMillis, now));
        }
        if (!windows.containsKey(key) && windows.size() >= maxTrackedKeys) {
            purgeExpiredKeys(now, windowMillis);
        }
        Deque<Long> timestamps = windows.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        long oldestAllowed = now - windowMillis;
        while (!timestamps.isEmpty() && timestamps.peekFirst() <= oldestAllowed) {
            timestamps.removeFirst();
        }
        if (timestamps.size() >= limit) {
            return RateLimitDecision.deny(secondsUntil(timestamps.peekFirst() + windowMillis, now));
        }
        timestamps.addLast(now);
        return RateLimitDecision.allow();
    }

    /** Keys currently tracked. Never above the cap; visible for tests. */
    synchronized int trackedKeys() {
        return windows.size();
    }

    /**
     * Drops every key whose newest request already left the window: it would be allowed
     * again anyway, so keeping it only wastes memory.
     */
    private void purgeExpiredKeys(long now, long windowMillis) {
        long oldestAllowed = now - windowMillis;
        Iterator<Map.Entry<String, Deque<Long>>> entries = windows.entrySet().iterator();
        while (entries.hasNext()) {
            Deque<Long> timestamps = entries.next().getValue();
            if (timestamps.isEmpty() || timestamps.peekLast() <= oldestAllowed) {
                entries.remove();
            }
        }
    }

    /** Rounds up, so {@code Retry-After} never tells the client to retry too early. */
    private static long secondsUntil(long deadlineMillis, long nowMillis) {
        long remainingMillis = deadlineMillis - nowMillis;
        if (remainingMillis <= 0) {
            return 0;
        }
        return (remainingMillis + 999) / 1000;
    }
}
