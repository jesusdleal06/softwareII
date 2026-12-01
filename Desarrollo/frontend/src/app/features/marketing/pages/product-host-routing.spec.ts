/**
 * @vitest-environment-options {"url": "http://localhost/"}
 */
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { describe, expect, it } from 'vitest';
import { routes } from '../../../app.routes';
import { ClinicConfigService } from '../../../core/clinic/clinic-config.service';
import { CLOCK } from '../../../core/services/tokens';
import { createFakeStore, provideFakeStore } from '../../../shared/testing/fake-store';
import { settle, text } from '../../../shared/testing/dom';

// Loaded up front so a navigation resolves inside the harness instead of waiting on a
// dynamic import.
import '../../staff/pages/login-page';
import './product-landing-page';

/**
 * The host with no clinic (`localhost`, an address) is the product's own site: it must
 * show the SaaS page, never the site of a clinic it does not name. `localhost` is the one
 * host the API normalizes to no clinic at all, so it is the only spelling a test can use
 * to prove the rule.
 */
describe('product host routing', () => {
  function boot(): void {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: CLOCK, useValue: () => new Date(2026, 9, 14, 9, 10) },
        provideFakeStore(createFakeStore({ session: null })),
      ],
    });
  }

  async function open(url: string): Promise<HTMLElement> {
    const harness = await RouterTestingHarness.create(url);
    await settle();
    harness.detectChanges();
    await settle();
    harness.detectChanges();
    return harness.routeNativeElement as HTMLElement;
  }

  it('shows the product site on the host that names no clinic', async () => {
    boot();
    const el = await open('/');
    expect(TestBed.inject(Router).url).toBe('/');
    expect(text(el)).toContain('La agenda de tu clínica deja de depender');
    expect(text(el)).not.toContain('Agenda tu cita en 2 minutos');
  });

  it('asks the API for no clinic on that host', async () => {
    boot();
    await expect(TestBed.inject(ClinicConfigService).load()).resolves.toBeNull();
    expect(TestBed.inject(ClinicConfigService).clinic()).toBeNull();
  });

  it('keeps the staff sign-in reachable', async () => {
    boot();
    const el = await open('/ingreso');
    expect(TestBed.inject(Router).url).toBe('/ingreso');
    expect(text(el)).toContain('Ingreso del personal');
  });
});
