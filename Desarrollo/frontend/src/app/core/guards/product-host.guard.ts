import { type CanMatchFn } from '@angular/router';
import { clinicRequestTarget } from '../clinic/clinic-slug';
import { isPlatformHost } from '../clinic/platform-host';

/**
 * The product's own site lives on the host that names no clinic: the platform domain and
 * its `www` (CP-RF14-38), `localhost` in development, an address in a bare deployment.
 * `clinicRequestTarget` already answers `null` there, and `isPlatformHost` keeps the
 * panel's host out — the admin is the
 * operator's, never a marketing page (see `clinic-site.guard` for the mirror rule).
 *
 * Matching on the host, not on the loaded configuration, keeps the page reachable while
 * the API is still answering: a visitor asking for the product site never waits for a
 * clinic that does not exist.
 */
export const productHostGuard: CanMatchFn = () =>
  !isPlatformHost(location.hostname) && clinicRequestTarget(location.hostname) === null;
