import { isPlatformClinicSubdomain, isPlatformHost, isProductSiteHost } from './platform-host';

/** A valid DNS label: `villadent`, `odontologia-sonrisas`. */
const SLUG = /^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?$/;

/** Four dotted numbers are an address, never a clinic subdomain. */
const IPV4 = /^\d{1,3}(?:\.\d{1,3}){3}$/;

/**
 * Clinic slug requested by a hostname: the first DNS label of
 * `villadent.localhost` or `villadent.agendapro.co`.
 *
 * Returns `null` when the host names no clinic (`localhost`, an IP address,
 * an IPv6 literal, or a label that is not a valid slug), so the site never asks
 * the API for a clinic called `localhost`.
 */
export function clinicSlugFromHostname(hostname: string): string | null {
  const host = normalizeHostname(hostname);
  if (!host || IPV4.test(host) || host.startsWith('[') || !host.includes('.')) return null;
  const labels = host.split('.');
  // `www.villadent.co` names the same clinic as `villadent.co`.
  const label = labels[0] === 'www' && labels.length > 2 ? labels[1] : labels[0];
  return SLUG.test(label) ? label : null;
}

/** API routing hint; custom domains must never be interpreted as slugs. */
export function clinicRequestTarget(hostname: string):
  | { slug: string }
  | { host: string }
  | null {
  const host = normalizeHostname(hostname);
  if (!host.includes('.') || IPV4.test(host) || host.includes(':') || isPlatformHost(host)
    || isProductSiteHost(host)) {
    return null;
  }
  if (isPlatformClinicSubdomain(host)) {
    const slug = clinicSlugFromHostname(host);
    return slug ? { slug } : null;
  }
  return { host };
}

function normalizeHostname(hostname: string): string {
  return hostname.trim().toLowerCase().replace(/\.$/, '');
}
