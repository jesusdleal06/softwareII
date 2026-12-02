import { DOCUMENT } from '@angular/common';
import { InjectionToken, inject } from '@angular/core';
import { clinicSlugFromHostname } from '../../core/clinic/clinic-slug';

/**
 * Where the platform screen is open. A token of its own, defaulting to the real
 * location, so a spec can place the panel on any host and check the addresses it
 * builds without a browser.
 */
export const PAGE_HOST = new InjectionToken<Pick<Location, 'protocol' | 'hostname' | 'port'>>(
  'PAGE_HOST',
  { providedIn: 'root', factory: () => inject(DOCUMENT).location },
);

/** The clinic fields a public address depends on. */
export interface ClinicSiteAddress {
  readonly slug: string;
  readonly customDomain: string | null;
}

/**
 * Public address of a clinic: its verified custom domain when it has one, otherwise
 * `<slug>.<domain>` derived from the platform host (`admin.<domain>` or `<domain>`),
 * keeping the protocol and port. A host without that shape — a bare `localhost`, an
 * IPv4 or IPv6 address — yields `null`, so the caller names the slug instead of
 * inventing an address.
 */
export function clinicSiteUrl(
  host: Pick<Location, 'protocol' | 'hostname' | 'port'>,
  clinic: ClinicSiteAddress,
): string | null {
  const customDomain = (clinic.customDomain ?? '').trim().toLowerCase().replace(/\.$/, '');
  if (customDomain) return `https://${customDomain}`;

  const hostname = (host.hostname ?? '').replace(/\.$/, '').toLowerCase();
  if (!host.protocol || !clinicSlugFromHostname(hostname)) return null;

  const domain = hostname.split('.').slice(1).join('.');
  if (!domain) return null;

  return `${host.protocol}//${clinic.slug}.${domain}${host.port ? `:${host.port}` : ''}`;
}
