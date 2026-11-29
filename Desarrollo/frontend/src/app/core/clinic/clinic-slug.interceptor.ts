import { DOCUMENT } from '@angular/common';
import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { clinicSlugFromHostname } from './clinic-slug';
import { isPlatformHost } from './platform-host';

/**
 * Adds `X-Clinic-Slug` to every same-origin `/api/v1` call (S3). The slug comes
 * from `location.hostname`, so the API resolves the clinic of the site the user
 * opened. Assets and third-party URLs are never touched, and a host that names
 * no clinic sends no header (the API then falls back to its default tenant).
 *
 * The platform host sends no header either (S8): the API lets an explicit slug win over
 * `Host` and never falls back from it, so `X-Clinic-Slug: admin` would answer 404
 * `clinic_not_found` for the login and for every clinic call on the host that has no
 * clinic.
 */
export const clinicSlugInterceptor: HttpInterceptorFn = (request, next) => {
  const hostname = inject(DOCUMENT).location?.hostname ?? '';
  const slug = clinicSlugFromHostname(hostname);
  if (!slug || isPlatformHost(hostname) || !isClinicApiRequest(request.url, hostname)) {
    return next(request);
  }
  return next(request.clone({ setHeaders: { 'X-Clinic-Slug': slug } }));
};

/** `/api/v1` request of the host itself, either relative or absolute. */
function isClinicApiRequest(url: string, hostname: string): boolean {
  if (url.startsWith('/')) return isApiV1(url);
  let parsed: URL;
  try {
    parsed = new URL(url);
  } catch {
    return false;
  }
  return parsed.hostname === hostname && isApiV1(parsed.pathname);
}

function isApiV1(path: string): boolean {
  const pathname = path.split(/[?#]/)[0];
  return pathname === '/api/v1' || pathname.startsWith('/api/v1/');
}
