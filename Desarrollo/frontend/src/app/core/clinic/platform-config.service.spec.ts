import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { isPlatformHost, isProductSiteHost, setPlatformHosts } from './platform-host';
import { PLATFORM_CONFIG_TIMEOUT_MS, PlatformConfigService } from './platform-config.service';

/** GET /api/v1/public/platform: only the two hosts, no tenant data. */
const HOSTS = { domain: 'clinica.example.com', adminDomain: 'admin.clinica.example.com' };

function setup() {
  TestBed.resetTestingModule();
  TestBed.configureTestingModule({
    providers: [provideHttpClient(), provideHttpClientTesting()],
  });
  return {
    service: TestBed.inject(PlatformConfigService),
    http: TestBed.inject(HttpTestingController),
  };
}

describe('PlatformConfigService', () => {
  afterEach(() => {
    setPlatformHosts(null);
    vi.useRealTimers();
  });

  it('loads GET /api/v1/public/platform and applies the hosts the API publishes', async () => {
    const { service, http } = setup();
    const pending = service.load();
    const request = http.expectOne('/api/v1/public/platform');
    expect(request.request.method).toBe('GET');
    request.flush(HOSTS);

    await expect(pending).resolves.toBeUndefined();
    expect(isPlatformHost('admin.clinica.example.com')).toBe(true);
    expect(isProductSiteHost('clinica.example.com')).toBe(true);
    expect(isPlatformHost('admin.agendapro.co')).toBe(false);
    http.verify();
  });

  it('requests the hosts once and shares the answer between callers', async () => {
    const { service, http } = setup();
    const first = service.load();
    const second = service.load();
    http.expectOne('/api/v1/public/platform').flush(HOSTS);

    await expect(first).resolves.toBeUndefined();
    await expect(second).resolves.toBeUndefined();
    http.verify();
  });

  it('keeps the hardcoded hosts and never rejects on a network error', async () => {
    const { service, http } = setup();
    const pending = service.load();
    http.expectOne('/api/v1/public/platform').error(new ProgressEvent('error'));

    await expect(pending).resolves.toBeUndefined();
    expect(isPlatformHost('admin.agendapro.co')).toBe(true);
    expect(isPlatformHost('admin.clinica.example.com')).toBe(false);
  });

  it('keeps the hardcoded hosts on a non-200 answer', async () => {
    const { service, http } = setup();
    const pending = service.load();
    http
      .expectOne('/api/v1/public/platform')
      .flush({ code: 'clinic_not_found' }, { status: 404, statusText: 'Not Found' });

    await expect(pending).resolves.toBeUndefined();
    expect(isPlatformHost('admin.agendapro.co')).toBe(true);
    expect(isPlatformHost('admin.localhost')).toBe(true);
    expect(isPlatformHost('admin.clinica.example.com')).toBe(false);
  });

  it('keeps the hardcoded hosts on a payload it cannot read', async () => {
    const { service, http } = setup();
    const pending = service.load();
    http.expectOne('/api/v1/public/platform').flush({ domain: 42, adminDomain: null });

    await expect(pending).resolves.toBeUndefined();
    expect(isPlatformHost('admin.agendapro.co')).toBe(true);
  });

  it('keeps the hardcoded hosts when the API does not answer in time', async () => {
    const { service, http } = setup();
    vi.useFakeTimers();
    const pending = service.load();
    http.expectOne('/api/v1/public/platform');

    await vi.advanceTimersByTimeAsync(PLATFORM_CONFIG_TIMEOUT_MS);

    await expect(pending).resolves.toBeUndefined();
    expect(isPlatformHost('admin.agendapro.co')).toBe(true);
  });
});
