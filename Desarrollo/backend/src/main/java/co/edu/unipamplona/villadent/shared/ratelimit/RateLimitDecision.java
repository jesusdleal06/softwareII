package co.edu.unipamplona.villadent.shared.ratelimit;

/**
 * Answer of a rate limit for one request: allowed, or rejected with the number of
 * seconds the client must wait before the oldest counted request leaves the window.
 *
 * @param allowed whether the request may continue
 * @param retryAfterSeconds seconds until the window frees a slot; {@code 0} when allowed,
 *     never below {@code 1} when rejected, so {@code Retry-After} never asks for an
 *     immediate retry that the next request would reject again
 */
public record RateLimitDecision(boolean allowed, long retryAfterSeconds) {

    public static RateLimitDecision allow() {
        return new RateLimitDecision(true, 0);
    }

    public static RateLimitDecision deny(long retryAfterSeconds) {
        return new RateLimitDecision(false, Math.max(1, retryAfterSeconds));
    }
}
