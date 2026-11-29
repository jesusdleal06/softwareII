/**
 * Platform domain, mirrored from `app.platform.domain` in the API's
 * `application.properties` (default `agendapro.co`).
 */
const PLATFORM_DOMAIN = 'agendapro.co';

/** Label the API reserves for the platform panel: `app.platform.admin-domain` = `admin.<platform domain>`. */
const PLATFORM_ADMIN_LABEL = 'admin';

/**
 * Domain of the local stack. Only its `admin` subdomain is the platform panel: the API
 * normalizes a bare `localhost` to no host at all, so `localhost:4200` serves the default
 * clinic — the site of the development machine — and must keep loading a clinic.
 */
const LOCAL_DOMAIN = 'localhost';

/**
 * Whether `hostname` serves the platform panel instead of a clinic site (S8).
 *
 * A platform host has no clinic by design: the API answers `404` with
 * `{"code":"clinic_not_found"}` for `GET /api/v1/public/clinic` there, on purpose, so that
 * 404 must never turn into «Clínica no encontrada.» and the panel and the login must stay
 * reachable. The platform administrator signs in only on this host.
 *
 * The rule mirrors `TenantResolutionFilter#isPlatformHost` of the API, which owns it: the
 * host is `app.platform.domain` or `app.platform.admin-domain` (default
 * `admin.<platform domain>`). The spelling normalization is the one
 * `ReservedHosts#normalize` applies — trim, lower case, cut at the port, drop blanks.
 *
 * Keep `PLATFORM_DOMAIN`, `PLATFORM_ADMIN_LABEL` and `LOCAL_DOMAIN` in sync with
 * `Desarrollo/backend/src/main/resources/application.properties`
 * (`app.platform.domain`, `app.platform.admin-domain`). A platform host the API serves and
 * this list does not name takes the clinic path again: the panel and the platform login
 * become unreachable, which is the defect this function exists to prevent.
 */
export function isPlatformHost(hostname: string): boolean {
  const host = normalizeHost(hostname);
  if (!host) return false;
  if (host === PLATFORM_DOMAIN) return true;
  return [PLATFORM_DOMAIN, LOCAL_DOMAIN].some(
    (domain) => host === `${PLATFORM_ADMIN_LABEL}.${domain}`,
  );
}

/** Same normalization as `ReservedHosts#normalize`: trim, lower case, no port, no blanks. */
function normalizeHost(hostname: string): string | null {
  if (!hostname) return null;
  const trimmed = hostname.trim().toLowerCase();
  const portSeparator = trimmed.indexOf(':');
  const withoutPort = portSeparator >= 0 ? trimmed.slice(0, portSeparator) : trimmed;
  return withoutPort || null;
}
