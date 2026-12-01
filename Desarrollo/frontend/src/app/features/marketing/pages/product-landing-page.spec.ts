import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { THEME_STORAGE_KEY } from '../../../shared/browser/theme';
import { text } from '../../../shared/testing/dom';
import { ProductLandingPage } from './product-landing-page';

/**
 * The product's own site: what a clinic owner reads before buying. It is neutral by
 * design —no clinic name, no clinic colour, no clinic contact— because it speaks for
 * the SaaS, not for one tenant.
 */
describe('product landing page', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
  });

  function render(): HTMLElement {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ imports: [ProductLandingPage] });
    const fixture = TestBed.createComponent(ProductLandingPage);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('opens with the product promise and its three figures', () => {
    const el = render();
    expect(el.querySelector('h1')?.textContent).toContain(
      'La agenda de tu clínica deja de depender de una libreta y un teléfono ocupado',
    );
    expect(text(el)).toContain('2 min');
    expect(text(el)).toContain('24/7');
  });

  it('walks the four sections of the argument in order', () => {
    const el = render();
    const headings = Array.from(el.querySelectorAll('h2')).map((h) => h.textContent?.trim() ?? '');
    expect(headings).toHaveLength(5);
    expect(headings[0]).toContain('Una agenda en línea');
    expect(headings[1]).toContain('Para clínicas que coordinan citas');
    expect(headings[2]).toContain('Las funciones para organizar');
    expect(headings[3]).toContain('Menos coordinación por teléfono');
    expect(headings[4]).toContain('Veámoslo con los horarios de tu clínica');
  });

  it('lists the five features with what each one solves', () => {
    const items = Array.from(render().querySelectorAll('li h3')).map((h) => h.textContent?.trim());
    expect(items).toEqual([
      'Reserva pública',
      'Recordatorios por WhatsApp',
      'Agenda por odontólogo',
      'Reportes de ocupación',
      'Varias clínicas',
    ]);
  });

  it('navigates to its own sections and offers the demonstration', () => {
    const el = render();
    const hrefs = Array.from(el.querySelectorAll('nav a')).map((a) => a.getAttribute('href'));
    expect(hrefs).toEqual(['#que-es', '#para-quien', '#funciones', '#impacto']);
    const demo = el.querySelector('a[href^="mailto:hola@agendapro.co"]');
    expect(demo?.textContent).toContain('Pedir una demostración');
  });

  it('offers the light/dark switch on the product surface too', () => {
    const el = render();
    const button = el.querySelector('button[aria-pressed]') as HTMLButtonElement | null;
    expect(button?.getAttribute('aria-label')).toBe('Cambiar a tema oscuro');

    button?.click();

    expect(document.documentElement.classList.contains('dark')).toBe(true);
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');
  });

  it('shows the product mark next to the name in the header', () => {
    const el = render();
    const header = el.querySelector('header');

    expect(header?.querySelector('img[src="brand/agendapro-logo.svg"]')?.getAttribute('alt')).toBe(
      '',
    );
    expect(
      header?.querySelector('img[src="brand/agendapro-logo-dark.svg"]')?.getAttribute('alt'),
    ).toBe('');
    const badge = Array.from(header?.querySelectorAll('span') ?? []).find(
      (span) => span.textContent?.trim() === 'AP',
    );
    expect(badge).toBeUndefined();
    expect(header?.querySelector('a')?.textContent).toContain('AgendaPro');
  });

  it('names no clinic: the page belongs to the product', () => {
    const el = render();
    const body = text(el);
    expect(body).not.toContain('Villadent');
    expect(body).not.toContain('Centro Odontológico');
    // One landmark of each kind, so a screen reader can jump through the page.
    expect(el.querySelectorAll('header')).toHaveLength(1);
    expect(el.querySelectorAll('main')).toHaveLength(1);
    expect(el.querySelectorAll('footer')).toHaveLength(1);
    expect(el.querySelector('nav')?.getAttribute('aria-label')).toBe('Navegación principal');
  });
});
