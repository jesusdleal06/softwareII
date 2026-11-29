import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import {
  CLINIC_PRIMARY_PROPERTY,
  NEUTRAL_DESCRIPTION,
  NEUTRAL_TITLE,
} from './core/clinic/clinic-branding';
import { ClinicConfig } from './core/clinic/clinic-config.service';
import { PUBLIC_ROUTES } from './features/public/public.routes';
import { STAFF_ROUTES } from './features/staff/staff.routes';
import { provideFakeClinicConfig, VILLADENT } from './shared/testing/clinic-config.fixture';
import { App } from './app';
import { settle } from './shared/testing/dom';

/** A clinic whose colour is a bright yellow: 1.35:1 against white, far under AA. */
const LOW_CONTRAST: ClinicConfig = {
  ...VILLADENT,
  branding: { ...VILLADENT.branding, primaryColor: '#facc15' },
};

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideFakeClinicConfig()],
    }).compileComponents();
  });

  // The shell writes on the shared jsdom document: leave nothing behind for another file.
  afterEach(() => {
    document.documentElement.style.removeProperty(CLINIC_PRIMARY_PROPERTY);
    document.querySelector('meta[name="description"]')?.remove();
  });

  function render(clinic: ClinicConfig | null = VILLADENT): HTMLElement {
    TestBed.configureTestingModule({ providers: [provideFakeClinicConfig(clinic)] });
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function description(): string | null {
    return document.querySelector('meta[name="description"]')?.getAttribute('content') ?? null;
  }

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('should render a router outlet', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    await settle();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('router-outlet')).not.toBeNull();
  });

  it('names the page and the description after the clinic that answered (S7)', () => {
    render();
    expect(document.title).toBe('Centro Odontológico Villadent · AgendaPro');
    expect(description()).toBe('Odontología familiar en Villa del Rosario.');
  });

  it('applies the clinic colour as a custom property on the root (S7)', () => {
    render();
    expect(document.documentElement.style.getPropertyValue(CLINIC_PRIMARY_PROPERTY)).toBe('#0f766e');
  });

  it('keeps the default palette when the clinic colour misses WCAG AA against white (S7)', () => {
    render(LOW_CONTRAST);
    expect(document.documentElement.style.getPropertyValue(CLINIC_PRIMARY_PROPERTY)).toBe('');
    // The name still comes from the clinic: only the colour is refused.
    expect(document.title).toBe('Centro Odontológico Villadent · AgendaPro');
  });

  it('keeps the neutral brand when no clinic answered', () => {
    render(null);
    expect(document.title).toBe(NEUTRAL_TITLE);
    expect(description()).toBe(NEUTRAL_DESCRIPTION);
    expect(document.documentElement.style.getPropertyValue(CLINIC_PRIMARY_PROPERTY)).toBe('');
  });

  /**
   * A route `title` is written on every navigation, after this shell has named the page
   * after the clinic, so a clinic name baked into it would put Villadent back in the tab
   * of every other host. The titles stay descriptive and neutral: the clinic names the
   * page from here, once its configuration arrived.
   */
  it('keeps every route title neutral, naming only the product (S7)', () => {
    const titles = [...PUBLIC_ROUTES, ...STAFF_ROUTES]
      .map((route) => route.title)
      .filter((title): title is string => typeof title === 'string');
    expect(titles).toEqual([
      'AgendaPro',
      'Agendar cita · AgendaPro',
      'Tu cita · AgendaPro',
      'Ingreso del personal · AgendaPro',
      'Acceso denegado · AgendaPro',
      'Panel del personal · AgendaPro',
    ]);
  });

  it('ships the neutral title and description in index.html, naming no clinic (S7)', () => {
    const html = readFileSync(join(resolve(process.cwd()), 'src/index.html'), 'utf8');
    expect(html).toContain(`<title>${NEUTRAL_TITLE}</title>`);
    expect(html).toContain(`content="${NEUTRAL_DESCRIPTION}"`);
    // Crawlers that do not run JS see the neutral brand, never a clinic's neighbour. The
    // only pre-SaaS name left is the theme key the one-shot migration of S5 reads.
    expect(html.match(/villadent/gi) ?? []).toHaveLength(1);
    expect(html).toContain('villadent-theme');
  });
});
