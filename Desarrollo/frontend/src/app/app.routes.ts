import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { FORCED_PASSWORD_CHANGE_PATH, PasswordChangeGate } from './core/api/password-change';
import { Routes } from '@angular/router';
import { CLINIC_NOT_FOUND_PATH, clinicAvailabilityGuard } from './core/clinic/clinic-availability.guard';
import { MARKETING_ROUTES } from './features/marketing/marketing.routes';
import { PLATFORM_ROUTES } from './features/platform/platform.routes';
import { PUBLIC_ROUTES } from './features/public/public.routes';
import { STAFF_ROUTES } from './features/staff/staff.routes';

export const routes: Routes = [
  {
    // One guarded shell so that a host naming no clinic cannot render any screen
    // of the site (S1). Paths inside keep their own guards and redirects.
    path: '',
    canActivateChild: [
      (route, state) => {
        const path = `/${FORCED_PASSWORD_CHANGE_PATH}`;
        if (inject(PasswordChangeGate).required() && state.url.split(/[?#]/, 1)[0] !== path) {
          return inject(Router).parseUrl(path);
        }
        return clinicAvailabilityGuard(route, state);
      },
    ],
    children: [
      // The product site goes first: on a host that names no clinic both it and the clinic
      // landing could match `''`, and the product page is the one that belongs there.
      ...MARKETING_ROUTES,
      ...PUBLIC_ROUTES,
      ...STAFF_ROUTES,
      // S8: the platform screens are outside the staff shell but inside this one, so a host
      // whose clinic the API does not know can never render them. The platform host is the
      // exception: it names no clinic by design, and its panel and login are the site there
      // (`clinicAvailabilityGuard` lets a `platform` host through).
      ...PLATFORM_ROUTES,
      {
        path: CLINIC_NOT_FOUND_PATH,
        title: 'Clínica no encontrada',
        loadComponent: () =>
          import('./features/public/pages/clinic-not-found-page').then((m) => m.ClinicNotFoundPage),
      },
    ],
  },
  // Any other path belongs to no page; it shows the same screen, because on a host
  // that names no clinic it is the only one the site can show.
  { path: '**', redirectTo: CLINIC_NOT_FOUND_PATH },
];
