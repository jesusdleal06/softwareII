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
  const host = hostname.trim().toLowerCase().replace(/\.$/, '');
  if (!host || IPV4.test(host) || host.startsWith('[') || !host.includes('.')) return null;
  const labels = host.split('.');
  // `www.villadent.co` names the same clinic as `villadent.co`.
  const label = labels[0] === 'www' && labels.length > 2 ? labels[1] : labels[0];
  return SLUG.test(label) ? label : null;
}
