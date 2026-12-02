import { Routes } from '@angular/router';
import {
  PLATFORM_PATH,
  PLATFORM_ROLES,
  ROUTE_ROLES_KEY,
  authGuard,
  roleGuard,
} from '../../core/guards/staff-access';

/**
 * Platform administration (S8). It sits outside the staff shell, because that shell
 * lists the sections of one clinic, and it is guarded by role, so no menu entry is what
 * keeps the clinic staff out of it. Its own shell gives the panel a product header
 * without borrowing the sections of a clinic.
 */
export const PLATFORM_ROUTES: Routes = [
  {
    path: PLATFORM_PATH,
    title: 'Plataforma · AgendaPro',
    canActivate: [authGuard, roleGuard],
    data: { [ROUTE_ROLES_KEY]: PLATFORM_ROLES },
    loadComponent: () => import('./layout/platform-shell').then((m) => m.PlatformShell),
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./pages/platform-clinics-page').then((m) => m.PlatformClinicsPage),
      },
    ],
  },
];
