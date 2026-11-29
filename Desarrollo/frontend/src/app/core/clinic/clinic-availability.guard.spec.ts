import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, Router, UrlTree } from '@angular/router';
import { ClinicConfigService, ClinicStatus } from './clinic-config.service';
import { CLINIC_NOT_FOUND_PATH, clinicAvailabilityGuard } from './clinic-availability.guard';

describe('clinicAvailabilityGuard', () => {
  function run(status: ClinicStatus, childPath: string): boolean | UrlTree {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ClinicConfigService, useValue: { status: () => status } },
      ],
    });
    const child = { routeConfig: { path: childPath } } as ActivatedRouteSnapshot;
    return TestBed.runInInjectionContext(() => clinicAvailabilityGuard(child, {} as never)) as
      | boolean
      | UrlTree;
  }

  it('lets any screen load while the clinic is known', () => {
    expect(run('ready', 'agendar')).toBe(true);
  });

  it('sends every screen to the not-found page when the host names no clinic', () => {
    const result = run('notFound', 'agendar');
    expect(result instanceof UrlTree).toBe(true);
    expect(TestBed.inject(Router).serializeUrl(result as UrlTree)).toBe(`/${CLINIC_NOT_FOUND_PATH}`);
  });

  // S8: the platform host names no clinic, and its screens are the site there.
  it('S8: lets the platform screens through on the platform host', () => {
    expect(run('platform', 'plataforma')).toBe(true);
  });

  it('S8: lets the login through on the platform host, where the platform user signs in', () => {
    expect(run('platform', 'ingreso')).toBe(true);
  });

  it('allows the not-found page itself so the redirect cannot loop', () => {
    expect(run('notFound', CLINIC_NOT_FOUND_PATH)).toBe(true);
  });

  it('keeps the site usable when the clinic failed with an error other than 404', () => {
    expect(run('error', 'agendar')).toBe(true);
  });

  it('does not redirect before the clinic load has finished', () => {
    expect(run('loading', 'agendar')).toBe(true);
  });
});
