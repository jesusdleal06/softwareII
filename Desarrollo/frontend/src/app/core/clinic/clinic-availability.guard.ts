import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateChildFn, Router } from '@angular/router';
import { ClinicConfigService } from './clinic-config.service';

/**
 * Route of the clinic-not-found page. Single source of truth: both the guard and
 * `app.routes.ts` import it from here, so a rename cannot desynchronise them.
 */
export const CLINIC_NOT_FOUND_PATH = 'clinica-no-encontrada';

/**
 * A host that names no clinic cannot render any screen of the site (S1: «Si recibe
 * 404, muestra la página «Clínica no encontrada.»»). The app initializer has already
 * awaited the load, so the status is final when this runs.
 *
 * Only `notFound` redirects: when the API answered another error the site stays
 * usable, the not-found page itself is always allowed so the redirect cannot loop, and
 * the platform host (`platform`) is not a clinic site at all: its panel and its login are
 * the screens to reach there (S8).
 */
export const clinicAvailabilityGuard: CanActivateChildFn = (child: ActivatedRouteSnapshot, target) => {
  const clinic = inject(ClinicConfigService);
  const router = inject(Router);
  const check = () => clinic.status() !== 'notFound' || child.routeConfig?.path === CLINIC_NOT_FOUND_PATH
    || router.createUrlTree([CLINIC_NOT_FOUND_PATH]);

  // Bootstrap handles direct visits. On client navigation, switch context before
  // checking availability so a booking page sees its schedule and the landing stays neutral.
  if (router.navigated) {
    const path = target.url.split(/[?#]/, 1)[0];
    const previous = router.url.split(/[?#]/, 1)[0];
    if ((path === '/') !== (previous === '/') && clinic.slug() === null && clinic.status() !== 'platform') {
      return clinic.load(path).then(check);
    }
  }
  return check();
};
