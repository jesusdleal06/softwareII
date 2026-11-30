import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { firstValueFrom, timeout } from 'rxjs';
import { setPlatformHosts, PlatformHosts } from './platform-host';

/** `GET /api/v1/public/platform`: the platform hosts, and nothing else. */
export const PLATFORM_CONFIG_PATH = '/api/v1/public/platform';

/**
 * How long the bootstrap waits for the platform hosts. It runs before the first
 * screen and before every other request, so a hanging API must not hold the app.
 */
export const PLATFORM_CONFIG_TIMEOUT_MS = 3000;

/**
 * Platform hosts of this deployment (S8). The API owns `app.platform.domain`; asking it
 * keeps the client and the API agreeing after a deployment changes the domain, which
 * used to leave the panel unreachable because the client compared against a hardcoded
 * name.
 *
 * The app initializer awaits `load()` before anything else, because
 * `clinicSlugInterceptor` consults the decision on every request: a value still unknown
 * there would send `X-Clinic-Slug: admin` and the API would answer 404
 * `clinic_not_found`.
 */
@Injectable({ providedIn: 'root' })
export class PlatformConfigService {
  private readonly http = inject(HttpClient);
  private pending: Promise<void> | null = null;

  /**
   * Loads the hosts once and shares the result with every caller. The promise never
   * rejects: a network error, a timeout, a non-200 answer or a payload it cannot read
   * leaves the hardcoded fallback of `platform-host.ts` in use, so the rest of the site
   * keeps working instead of failing to start.
   */
  load(): Promise<void> {
    this.pending ??= this.fetch();
    return this.pending;
  }

  private async fetch(): Promise<void> {
    try {
      const hosts = await firstValueFrom(
        this.http
          .get<unknown>(PLATFORM_CONFIG_PATH)
          .pipe(timeout(PLATFORM_CONFIG_TIMEOUT_MS)),
      );
      setPlatformHosts(asPublishedHosts(hosts));
    } catch {
      setPlatformHosts(null);
    }
  }
}

/** The payload as the API sends it; `setPlatformHosts` validates each field. */
function asPublishedHosts(payload: unknown): Partial<PlatformHosts> | null {
  return typeof payload === 'object' && payload !== null ? (payload as Partial<PlatformHosts>) : null;
}
