package co.edu.unipamplona.villadent.shared.tenancy;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Hosts that are never a clinic's custom domain, shared by the platform
 * registration validation ({@code UpdatePlatformClinicService}) and the request
 * routing ({@link TenantResolutionFilter}).
 *
 * <p>{@code APP_PLATFORM_RESERVED_HOSTS} overrides the list when it names at least
 * one host. A blank value — the variable defined but empty, or not defined at all,
 * because {@code application.properties} maps both to an empty property — keeps
 * {@link #SYSTEM_DEFAULT} (CP-RF14-19): a blank variable must not turn the
 * production proxy into a registrable custom domain nor make it route like a
 * clinic site.
 */
public final class ReservedHosts {

    /**
     * Reserved on every environment unless the variable is set to a non-blank list.
     * The single default: both the registration validation and the routing read it
     * from here, so they can never disagree.
     */
    public static final String SYSTEM_DEFAULT = "rpi-edge-node.taile6a422.ts.net";

    private ReservedHosts() {
    }

    /**
     * The effective reserved hosts: the normalized configured list, or the system
     * default when the configured value is blank.
     */
    public static List<String> resolve(String configured) {
        List<String> hosts = parse(configured);
        return hosts.isEmpty() ? parse(SYSTEM_DEFAULT) : hosts;
    }

    /**
     * Normalizes a comma-separated list: trimmed, lower case, without the port, and
     * empty entries dropped. A blank value yields an empty list.
     */
    public static List<String> parse(String configured) {
        if (configured == null) {
            return List.of();
        }
        return Arrays.stream(configured.split(","))
                .map(ReservedHosts::normalize)
                .filter(Objects::nonNull)
                .toList();
    }

    private static String normalize(String host) {
        if (host == null) {
            return null;
        }
        String normalized = host.trim().toLowerCase(Locale.ROOT);
        int portSeparator = normalized.indexOf(':');
        if (portSeparator >= 0) {
            normalized = normalized.substring(0, portSeparator);
        }
        return normalized.isEmpty() ? null : normalized;
    }
}
