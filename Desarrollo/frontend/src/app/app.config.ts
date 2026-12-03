import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter, TitleStrategy, withComponentInputBinding } from '@angular/router';
import { passwordChangeInterceptor } from './core/api/password-change.interceptor';
import { clinicSlugInterceptor } from './core/clinic/clinic-slug.interceptor';
import { ClinicTitleStrategy } from './core/clinic/clinic-title-strategy';
import { loadHostConfiguration } from './core/clinic/host-startup';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withInterceptors([clinicSlugInterceptor, passwordChangeInterceptor])),
    provideRouter(routes, withComponentInputBinding()),
    // Names the tab after the route and the clinic of the host (S7). It replaces the
    // default strategy, which put the static route title back on every navigation and
    // left the clinic name only until the visitor moved; it is registered after
    // `provideRouter` because the later provider wins.
    { provide: TitleStrategy, useClass: ClinicTitleStrategy },
    // Which host is the platform panel (S8) is needed before the first request: the
    // clinic slug interceptor consults it on every call. The clinic of the host is
    // needed before the first screen renders. Angular runs initializers concurrently,
    // so both loads share one initializer that awaits the platform hosts first.
    provideAppInitializer(loadHostConfiguration),
  ],
};
