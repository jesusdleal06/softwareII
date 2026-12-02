import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../../app.routes';
import { CLINIC_NOT_FOUND_PATH } from '../../../core/clinic/clinic-availability.guard';
import { ClinicConfigService } from '../../../core/clinic/clinic-config.service';
import { ROUTE_ROLES_KEY } from '../../../core/guards/staff-access';
import { settle, text } from '../../../shared/testing/dom';
import { ClinicNotFoundPage } from './clinic-not-found-page';

describe('ClinicNotFoundPage', () => {
  async function show(): Promise<HTMLElement> {
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({ imports: [ClinicNotFoundPage] }).compileComponents();
    const fixture = TestBed.createComponent(ClinicNotFoundPage);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows the exact message «Clínica no encontrada.»', async () => {
    const el = await show();
    expect(el.querySelector('h1')?.textContent?.trim()).toBe('Clínica no encontrada.');
  });

  it('adds a short neutral explanation without advertising a clinic', async () => {
    const el = await show();
    const body = text(el);
    expect(body).toContain('Clínica no encontrada.');
    expect(body.length).toBeGreaterThan('Clínica no encontrada.'.length + 30);
    // No clinic is known on this host, so no clinic contact details may appear.
    expect(body).not.toContain('Villadent');
    expect(el.querySelector('header')).toBeNull();
    expect(el.querySelector('footer')).toBeNull();
  });

  it('is the route of any path that belongs to no page, after the existing routes', async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideRouter(routes)] });
    const harness = await RouterTestingHarness.create('/una-ruta-que-no-existe');
    await settle();
    harness.detectChanges();
    expect(text(harness.routeNativeElement as HTMLElement)).toContain('Clínica no encontrada.');
  });

  it('sends every screen to the not-found page when the host names no clinic', async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        { provide: ClinicConfigService, useValue: { status: () => 'notFound' as const } },
      ],
    });
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/agendar');
    await settle();
    harness.detectChanges();
    expect(TestBed.inject(Router).url).toBe(`/${CLINIC_NOT_FOUND_PATH}`);
    expect(text(harness.routeNativeElement as HTMLElement)).toContain('Clínica no encontrada.');
  });

  it('keeps the public, staff and platform routes under one guarded shell, with the catch-all last', () => {
    const shell = routes[0];
    const paths = (shell.children ?? []).map((route) => route.path);
    expect(paths).toEqual(
      expect.arrayContaining([
        '',
        'agendar',
        'cita/:token',
        'ingreso',
        'panel',
        'plataforma',
        CLINIC_NOT_FOUND_PATH,
      ]),
    );
    expect(shell.canActivateChild).toHaveLength(1);
    expect(routes.at(-1)?.path).toBe('**');
    // A guarded route keeps its guard: the shell adds one, it does not replace any.
    const panel = (shell.children ?? []).find((route) => route.path === 'panel');
    expect(panel?.canActivate).toHaveLength(1);
    expect(panel?.children?.length).toBeGreaterThan(0);
  });

  // S8: the platform screens live outside the staff shell because that shell lists the
  // sections of one clinic, and the role check is a guard, not a hidden menu entry.
  it('keeps the platform screen outside the staff shell and behind the platform role', () => {
    const shell = routes[0];
    const platform = (shell.children ?? []).find((route) => route.path === 'plataforma');

    expect(shell.children?.some((route) => route.path === 'panel')).toBe(true);
    expect(platform).toBeDefined();
    expect(platform?.title).toBe('Plataforma · AgendaPro');
    expect(platform?.canActivate).toHaveLength(2);
    expect(platform?.data?.[ROUTE_ROLES_KEY]).toEqual(['Plataforma']);
    expect(platform?.children).toHaveLength(1);
    expect(platform?.children?.[0]?.path).toBe('');
  });
});
