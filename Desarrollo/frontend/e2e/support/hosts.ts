/**
 * Hosts of the e2e stack (S13, CP-RF14-14).
 *
 * One Compose stack serves two clinic sites: every `*.localhost` name resolves to
 * 127.0.0.1 in the browsers Playwright drives, and the frontend derives the clinic slug
 * from `location.hostname` and sends `X-Clinic-Slug`, so `villadent.localhost:4291` and
 * `demo.localhost:4291` both reach the same dev server and the proxy forwards the header
 * to the API, which resolves a different clinic for each one.
 *
 * `E2E_BASE_URL` stays the single origin the rest of the suite uses: its host names no
 * clinic, so the app and the API fall back to the default clinic. The clinic origins are
 * derived from it by swapping the host name and keeping protocol and port, which is why
 * the two-host case never needs a second stack.
 */

/** Origin `playwright.config.ts` uses when `E2E_BASE_URL` is not set. */
export const DEFAULT_BASE_URL = 'http://localhost:4291';
/** API the e2e support talks to when `E2E_API_URL` is not set. */
export const DEFAULT_API_URL = 'http://localhost:8091';

export const BASE_URL = process.env.E2E_BASE_URL ?? DEFAULT_BASE_URL;
export const API_URL = process.env.E2E_API_URL ?? DEFAULT_API_URL;

/** Clinic 1, `Centro Odontológico Villadent`, inserted by the Flyway migrations. */
export const CLINIC_A_HOST = process.env.E2E_CLINIC_A_HOST ?? 'villadent.localhost';
/** The second seeded clinic, `Clínica Demo`, created by `DemoClinicSeeder`. */
export const CLINIC_B_HOST = process.env.E2E_CLINIC_B_HOST ?? 'demo.localhost';

/** A valid DNS label, the same shape the clinics table accepts for a slug. */
const SLUG = /^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?$/;

/** Clinic the host names: the slug the frontend derives and sends in `X-Clinic-Slug`. */
export function clinicSlugFromHost(host: string): string {
  const slug = host.trim().toLowerCase().split('.')[0] ?? '';
  if (!SLUG.test(slug)) {
    throw new Error(`"${host}" does not name a clinic (E2E_CLINIC_A_HOST / E2E_CLINIC_B_HOST)`);
  }
  return slug;
}

export const CLINIC_A_SLUG = clinicSlugFromHost(CLINIC_A_HOST);
export const CLINIC_B_SLUG = clinicSlugFromHost(CLINIC_B_HOST);

/** The stack origin reached through `host`: same protocol and port as `baseUrl`. */
export function clinicOrigin(host: string, baseUrl: string = BASE_URL): string {
  const url = new URL(baseUrl);
  url.hostname = host;
  return url.origin;
}

export const CLINIC_A_ORIGIN = clinicOrigin(CLINIC_A_HOST);
export const CLINIC_B_ORIGIN = clinicOrigin(CLINIC_B_HOST);
