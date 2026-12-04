/**
 * Rules that keep secrets and the patient's link out of what the browser sends to Sentry.
 * The personal appointment link and the e-mail links carry a token that grants access, so
 * every URL is rewritten before an event, a transaction or a breadcrumb leaves the page.
 */

const TOKEN_PATHS = /(\/cita\/|\/appointments\/manage\/)[^/?#\s"']+/g;
const TOKEN_PARAMS = /([?&](?:token|hub\.verify_token)=)[^&#\s"']*/g;

export type SentryEnvironment = 'development' | 'production';

export function scrubUrl(value: string): string {
  return value.replace(TOKEN_PATHS, '$1[token]').replace(TOKEN_PARAMS, '$1[Filtered]');
}

/** Applies {@link scrubUrl} to every string of an event, wherever the SDK put the URL. */
export function scrubDeep<T>(value: T): T {
  if (typeof value === 'string') return scrubUrl(value) as T;
  if (Array.isArray(value)) return value.map((item) => scrubDeep(item)) as T;
  if (value !== null && typeof value === 'object') {
    const copy: Record<string, unknown> = {};
    for (const [key, item] of Object.entries(value)) copy[key] = scrubDeep(item);
    return copy as T;
  }
  return value;
}

export function sentryEnvironment(hostname: string): SentryEnvironment {
  const host = hostname.toLowerCase();
  const local = host === 'localhost' || host.endsWith('.localhost') || host === '127.0.0.1';
  return local ? 'development' : 'production';
}

/** Every trace locally, so one shows up when checking; one in ten in production. */
export function sentryTracesSampleRate(environment: SentryEnvironment): number {
  return environment === 'production' ? 0.1 : 1;
}
