import { inject } from '@angular/core';
import { ClinicConfigService } from './clinic-config.service';
import { PlatformConfigService } from './platform-config.service';

/**
 * Startup of the host (S8, S1): the platform hosts first, then the clinic.
 *
 * Angular runs app initializers concurrently, so two separate initializers let the
 * clinic request leave before `GET /api/v1/public/platform` answered. The slug
 * interceptor then judged the host against the fallback domain and sent
 * `X-Clinic-Host` for a platform subdomain, and the API answered 404
 * «Clínica no encontrada.». Neither load rejects, so the chain always completes.
 */
export function loadHostConfiguration(): Promise<void> {
  const platform = inject(PlatformConfigService);
  const clinic = inject(ClinicConfigService);
  return platform
    .load()
    .then(() => clinic.load())
    .then(() => undefined);
}
