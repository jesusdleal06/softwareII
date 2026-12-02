import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter, TitleStrategy, withComponentInputBinding } from '@angular/router';
import { passwordChangeInterceptor } from './core/api/password-change.interceptor';
import { ClinicConfigService } from './core/clinic/clinic-config.service';
import { clinicSlugInterceptor } from './core/clinic/clinic-slug.interceptor';
import { ClinicTitleStrategy } from './core/clinic/clinic-title-strategy';
import { PlatformConfigService } from './core/clinic/platform-config.service';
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
    // clinic slug interceptor consults it on every call, so an unknown value would send
    // the wrong `X-Clinic-Slug`. `load()` never rejects; on any failure the hardcoded
    // fallback hosts stay in use. It is registered before the clinic load, which is
    // itself a request that consults the decision.
    provideAppInitializer(() => inject(PlatformConfigService).load()),
    // The clinic of the host is needed before the first screen renders. `load()`
    // never rejects: a 404 shows the not-found page and any other failure keeps
    // the rest of the site usable instead of blocking startup.
    provideAppInitializer(() => inject(ClinicConfigService).load().then(() => undefined)),
  ],
};
