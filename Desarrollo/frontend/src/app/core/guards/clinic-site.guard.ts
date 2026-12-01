import { inject } from '@angular/core';
import { type CanMatchFn, Router } from '@angular/router';
import { isPlatformHost } from '../clinic/platform-host';
import { PLATFORM_HOME_PATH } from './staff-access';

/**
 * The patient site belongs to a clinic (S1), and the platform host names none by design:
 * `GET /api/v1/public/clinic` answers 404 there on purpose. Without this rule the three
 * public screens still match on that host, so the operator lands on «Agenda tu cita en 2
 * minutos» — the site of a clinic that is not theirs — and a booking flow runs on the host
 * that holds the panel.
 *
 * The answers are the panel, which sends an anonymous visitor on to the sign-in and an
 * authenticated administrator to the clinic list: one path, no second screen to keep.
 *
 * A `canMatch` guard, not `canActivate`, so the lazy component of each public screen is
 * never downloaded on the platform host either.
 */
export const clinicSiteGuard: CanMatchFn = () => {
  if (!isPlatformHost(location.hostname)) return true;
  return inject(Router).parseUrl(PLATFORM_HOME_PATH);
};
