import { DOCUMENT } from '@angular/common';
import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { clinicRequestTarget } from './clinic-slug';
import { PLATFORM_CONFIG_PATH } from './platform-config.service';

/** Sends one clinic routing hint on the site's API calls, except for platform discovery. */
export const clinicSlugInterceptor: HttpInterceptorFn = (request, next) => {
  const hostname = inject(DOCUMENT).location?.hostname ?? '';
  if (!isClinicApiRequest(request.url, hostname) || pathnameOf(request.url) === PLATFORM_CONFIG_PATH) {
    return next(request);
  }

  const target = clinicRequestTarget(hostname);
  if (!target) return next(request);
  const headers = 'slug' in target
    ? request.headers.delete('X-Clinic-Host').set('X-Clinic-Slug', target.slug)
    : request.headers.delete('X-Clinic-Slug').set('X-Clinic-Host', target.host);
  return next(request.clone({ headers }));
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

/** Path of a relative or absolute URL, without query or fragment; `null` when unparsable. */
function pathnameOf(url: string): string | null {
  if (url.startsWith('/')) return url.split(/[?#]/)[0];
  try {
    return new URL(url).pathname;
  } catch {
    return null;
  }
}
