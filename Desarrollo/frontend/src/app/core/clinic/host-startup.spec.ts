import { DOCUMENT } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { clinicSlugInterceptor } from './clinic-slug.interceptor';
import { loadHostConfiguration } from './host-startup';
import { PLATFORM_CONFIG_PATH } from './platform-config.service';
import { setPlatformHosts } from './platform-host';

function setup(hostname: string) {
  TestBed.resetTestingModule();
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(withInterceptors([clinicSlugInterceptor])),
      provideHttpClientTesting(),
      { provide: DOCUMENT, useValue: { location: { hostname, pathname: '/reservar' } } },
    ],
  });
  return TestBed.inject(HttpTestingController);
}

describe('loadHostConfiguration', () => {
  afterEach(() => setPlatformHosts(null));

  it('asks for the clinic only after the platform domain is known', async () => {
    const http = setup('villadent.agendapro-app.me');
    const startup = TestBed.runInInjectionContext(() => loadHostConfiguration());

    http.expectNone('/api/v1/public/clinic');
    http.expectOne(PLATFORM_CONFIG_PATH).flush({
      domain: 'agendapro-app.me',
      adminDomain: 'admin.agendapro-app.me',
    });
    await Promise.resolve();
    await Promise.resolve();

    const clinic = http.expectOne('/api/v1/public/clinic');
    expect(clinic.request.headers.get('X-Clinic-Slug')).toBe('villadent');
    expect(clinic.request.headers.has('X-Clinic-Host')).toBe(false);
    clinic.flush({ slug: 'villadent' });
    await expect(startup).resolves.toBeUndefined();
  });

  it('keeps a custom domain as X-Clinic-Host once the platform domain is known', async () => {
    const http = setup('citas.villadent.com');
    const startup = TestBed.runInInjectionContext(() => loadHostConfiguration());

    http.expectOne(PLATFORM_CONFIG_PATH).flush({ domain: 'agendapro-app.me' });
    await Promise.resolve();
    await Promise.resolve();

    const clinic = http.expectOne('/api/v1/public/clinic');
    expect(clinic.request.headers.get('X-Clinic-Host')).toBe('citas.villadent.com');
    clinic.flush({ slug: 'villadent' });
    await expect(startup).resolves.toBeUndefined();
  });
});
