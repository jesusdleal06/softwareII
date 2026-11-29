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
    request.flush('');
  });

  it('leaves third-party calls alone, even under /api/v1', () => {
    const { client, backend } = setup();
    client.get('https://fonts.googleapis.com/css2?family=Inter').subscribe();
    const fonts = backend.expectOne('https://fonts.googleapis.com/css2?family=Inter');
    expect(fonts.request.headers.has('X-Clinic-Slug')).toBe(false);
    fonts.flush('');

    client.get('https://otra-clinica.example/api/v1/public/clinic').subscribe();
    const other = backend.expectOne('https://otra-clinica.example/api/v1/public/clinic');
    expect(other.request.headers.has('X-Clinic-Slug')).toBe(false);
    other.flush({});
  });

  it('sends no header when the host does not name a clinic', () => {
    const { client, backend } = setup('localhost');
    client.get('/api/v1/public/clinic').subscribe();
    const request = backend.expectOne('/api/v1/public/clinic');
    expect(request.request.headers.has('X-Clinic-Slug')).toBe(false);
    request.flush({});
  });
});
