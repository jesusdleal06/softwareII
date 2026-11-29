import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { ClinicConfigService } from './core/clinic/clinic-config.service';
import { clinicSlugInterceptor } from './core/clinic/clinic-slug.interceptor';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withInterceptors([clinicSlugInterceptor])),
    provideRouter(routes, withComponentInputBinding()),
    // The clinic of the host is needed before the first screen renders. `load()`
    // never rejects: a 404 shows the not-found page and any other failure keeps
    // the rest of the site usable instead of blocking startup.
    provideAppInitializer(() => inject(ClinicConfigService).load().then(() => undefined)),
  ],
};
