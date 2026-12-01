import { Routes } from '@angular/router';

export const PUBLIC_ROUTES: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'AgendaPro',
    loadComponent: () => import('./pages/landing-page').then((m) => m.LandingPage),
  },
  {
    path: 'agendar',
    title: 'Agendar cita · AgendaPro',
    loadComponent: () => import('./pages/booking-page').then((m) => m.BookingPage),
  },
  {
    path: 'cita/:token',
    title: 'Tu cita · AgendaPro',
    loadComponent: () => import('./pages/appointment-page').then((m) => m.AppointmentPage),
  },
  {
    // Target of the confirmation link of the staff mail (S5): the token travels in the
    // query string, `?token=...`.
    path: 'verificar-correo',
    title: 'Verificar correo',
    loadComponent: () => import('./pages/verify-email-page').then((m) => m.VerifyEmailPage),
  },
];
