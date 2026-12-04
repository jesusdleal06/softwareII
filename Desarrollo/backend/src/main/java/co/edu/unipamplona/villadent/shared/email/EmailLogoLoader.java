package co.edu.unipamplona.villadent.shared.email;

import java.util.Optional;
import java.util.Set;

/**
 * Reads the logo a message shows from an address the caller trusts. The set of allowed
 * hosts is the guard against fetching an arbitrary address: the mail sends in the
 * background, so an unknown host is refused instead of followed.
 */
@FunctionalInterface
public interface EmailLogoLoader {

    /**
     * The logo at {@code url}, or empty when the host is not allowed, the request fails,
     * the answer is not a raster image, or the file is too large. A logo never blocks the
     * mail: every failure is silence.
     */
    Optional<InlineImage> load(String url, Set<String> allowedHosts);
}
