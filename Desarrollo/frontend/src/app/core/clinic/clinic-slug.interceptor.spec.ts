import { DOCUMENT } from '@angular/common';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { clinicSlugInterceptor } from './clinic-slug.interceptor';

function setup(hostname = 'villadent.localhost') {
  TestBed.resetTestingModule();
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(withInterceptors([clinicSlugInterceptor])),
      provideHttpClientTesting(),
      { provide: DOCUMENT, useValue: { location: { hostname } } },
    ],
  });
  return { client: TestBed.inject(HttpClient), backend: TestBed.inject(HttpTestingController) };
}

describe('clinicSlugInterceptor', () => {
  it('CP-RF14-21: sends X-Clinic-Host and no X-Clinic-Slug on a custom domain', () => {
    const { client, backend } = setup('Citas.Villadent.com.');
    client.get('/api/v1/public/clinic', { headers: { 'X-Clinic-Slug': 'citas' } }).subscribe();
    const request = backend.expectOne('/api/v1/public/clinic');
    expect(request.request.headers.get('X-Clinic-Host')).toBe('citas.villadent.com');
    expect(request.request.headers.has('X-Clinic-Slug')).toBe(false);
    request.flush({});
  });

  it('adds X-Clinic-Slug, derived from the hostname, to /api/v1 calls', () => {
    const { client, backend } = setup('villadent.localhost');
    client.get('/api/v1/public/clinic').subscribe();
    const request = backend.expectOne('/api/v1/public/clinic');
    expect(request.request.headers.get('X-Clinic-Slug')).toBe('villadent');
    request.flush({});
    backend.verify();
  });

  it('adds the header to every /api/v1 resource, not only the clinic', () => {
    const { client, backend } = setup('odontologia-sonrisas.agendapro.co');
    const pending = [
      client.get('/api/v1/public/dentists').subscribe(),
      client.post('/api/v1/public/appointments', {}).subscribe(),
      client.get('/api/v1/reports').subscribe(),
    ];
    for (const request of backend.match((r) => r.url.startsWith('/api/v1/'))) {
      expect(request.request.headers.get('X-Clinic-Slug')).toBe('odontologia-sonrisas');
      expect(request.request.headers.has('X-Clinic-Host')).toBe(false);
      request.flush({});
    }
    expect(pending).toHaveLength(3);
    backend.verify();
  });

  it('adds the header to an absolute call of the same host', () => {
    const { client, backend } = setup('villadent.localhost');
    client.get('https://villadent.localhost/api/v1/public/dentists').subscribe();
    const request = backend.expectOne('https://villadent.localhost/api/v1/public/dentists');
    expect(request.request.headers.get('X-Clinic-Slug')).toBe('villadent');
    request.flush([]);
  });

  it('leaves assets alone', () => {
    const { client, backend } = setup();
    client.get('/assets/logo.svg', { responseType: 'text' }).subscribe();
    const request = backend.expectOne('/assets/logo.svg');
    expect(request.request.headers.has('X-Clinic-Slug')).toBe(false);
    expect(request.request.headers.has('X-Clinic-Host')).toBe(false);
    request.flush('');
  });

  it('leaves third-party calls alone, even under /api/v1', () => {
    const { client, backend } = setup();
    client.get('https://fonts.googleapis.com/css2?family=Inter').subscribe();
    const fonts = backend.expectOne('https://fonts.googleapis.com/css2?family=Inter');
    expect(fonts.request.headers.has('X-Clinic-Slug')).toBe(false);
    expect(fonts.request.headers.has('X-Clinic-Host')).toBe(false);
    fonts.flush('');

    client.get('https://otra-clinica.example/api/v1/public/clinic').subscribe();
    const other = backend.expectOne('https://otra-clinica.example/api/v1/public/clinic');
    expect(other.request.headers.has('X-Clinic-Slug')).toBe(false);
    expect(other.request.headers.has('X-Clinic-Host')).toBe(false);
    other.flush({});
  });

  // S8: the API gives an explicit slug precedence over Host and never falls back from it,
  // so «admin» on the platform host answers 404 clinic_not_found for login and for every
  // clinic call. The platform host must send no slug at all.
  it('S8: sends no clinic slug on the platform host', () => {
    const { client, backend } = setup('admin.localhost');
    client.get('/api/v1/public/clinic').subscribe();
    client.post('/api/v1/auth/login', {}).subscribe();

    const clinic = backend.expectOne('/api/v1/public/clinic');
    expect(clinic.request.headers.has('X-Clinic-Slug')).toBe(false);
    expect(clinic.request.headers.has('X-Clinic-Host')).toBe(false);
    clinic.flush({});

    const login = backend.expectOne('/api/v1/auth/login');
    expect(login.request.headers.has('X-Clinic-Slug')).toBe(false);
    expect(login.request.headers.has('X-Clinic-Host')).toBe(false);
    login.flush({});
    backend.verify();
  });

  // `/api/v1/public/platform` is what tells the client whether the host is the
  // platform, so it cannot depend on that answer: on a renamed platform domain its
  // first label is «admin», and «X-Clinic-Slug: admin» answers 404 clinic_not_found
  // for the request that teaches the client the platform domain.
  it('sends no clinic slug for the platform config, whatever the host', () => {
    const { client, backend } = setup('admin.clinica.example.com');
    client.get('/api/v1/public/platform').subscribe();
    const request = backend.expectOne('/api/v1/public/platform');
    expect(request.request.headers.has('X-Clinic-Slug')).toBe(false);
    expect(request.request.headers.has('X-Clinic-Host')).toBe(false);
    request.flush({ domain: 'clinica.example.com', adminDomain: 'admin.clinica.example.com' });
    backend.verify();
  });

  it.each(['localhost', '127.0.0.1', '[::1]', 'agendapro.co'])('sends neither header on %s', (host) => {
    const { client, backend } = setup(host);
    client.get('/api/v1/public/clinic').subscribe();
    const request = backend.expectOne('/api/v1/public/clinic');
    expect(request.request.headers.has('X-Clinic-Slug')).toBe(false);
    expect(request.request.headers.has('X-Clinic-Host')).toBe(false);
    request.flush({});
  });
});
