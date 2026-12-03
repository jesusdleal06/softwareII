import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { Assistant, Dentist } from '../../../core/models';
import { formatTime } from '../../../core/domain';
import { ClinicConfig } from '../../../core/clinic/clinic-config.service';
import {
  ASSISTANTS,
  createFakeStore,
  DENTISTS,
  FakeStore,
  provideFakeStore,
} from '../../../shared/testing/fake-store';
import { settle, text } from '../../../shared/testing/dom';
import { provideFakeClinicConfig, VILLADENT } from '../../../shared/testing/clinic-config.fixture';
import { whatsappLink } from '../../../core/config/clinic';
import { LandingPage } from './landing-page';

// Wednesday 2026-10-14 09:10 (the project's fixture instant).
const NOW = new Date(2026, 9, 14, 9, 10);

describe('LandingPage', () => {
  let fixture: ComponentFixture<LandingPage>;
  let el: HTMLElement;
  let store: FakeStore;

  async function render(
    options: {
      availability?: string[];
      dentists?: Dentist[];
      assistants?: Assistant[];
      catalogFailure?: boolean;
      availabilityFailure?: boolean;
      now?: Date;
      /** Clinic that answered this host; `null` is a host with no clinic. */
      clinic?: ClinicConfig | null;
    } = {},
  ): Promise<void> {
    store = createFakeStore({ now: options.now ?? NOW, session: null });
    if (options.dentists) store.dentistsState.set(options.dentists);
    // The team section is asserted per case: a case that names no assistant gets none.
    store.assistantsState.set(options.assistants ?? []);
    store.availability.mockResolvedValue(options.availability ?? ['09:00', '10:00', '11:00']);
    if (options.catalogFailure)
      store.ensureCatalogs.mockRejectedValue(new Error('Catalog offline'));
    if (options.availabilityFailure)
      store.availability.mockRejectedValue(new Error('Availability offline'));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideFakeStore(store),
        provideFakeClinicConfig(options.clinic === undefined ? VILLADENT : options.clinic),
      ],
    });
    fixture = TestBed.createComponent(LandingPage);
    fixture.detectChanges();
    el = fixture.nativeElement as HTMLElement;
    expect(text(el.querySelector('aside [role="status"]')!)).toBe(
      'Buscando los próximos horarios…',
    );
    await fixture.whenStable();
    await settle();
    fixture.detectChanges();
  }

  /** First section of the page: the hero. */
  function hero(): HTMLElement {
    return el.querySelector('main > section') as HTMLElement;
  }

  it('keeps the hero at four text elements: no brand pill and no tagline under the CTA', async () => {
    await render();
    // The availability panel is a separate object; count only the hero's copy.
    const copy = hero().cloneNode(true) as HTMLElement;
    copy.querySelector('aside')?.remove();
    // 1 headline + 1 subtext + 2 CTAs (primary + secondary) = 4.
    expect(copy.querySelectorAll('h1, h2, p, a, button').length).toBeLessThanOrEqual(4);

    const heroText = text(hero());
    expect(heroText).not.toContain('Centro Odontológico Villadent');
    expect(heroText).not.toContain('¿Ya tienes una cita?');
    expect(heroText).toContain('Agenda tu cita en 2 minutos');
  });

  /**
   * L10: the hero used to say «escoge tu horario en Villadent» on every host. The copy
   * names the clinic that answered, and a host with no clinic gets a neutral sentence.
   */
  it('names the clinic of the host in the hero subtext, never a fixed clinic (S7)', async () => {
    const SONRISA: ClinicConfig = {
      ...VILLADENT,
      slug: 'sonrisa',
      name: 'Clínica Odontológica Sonrisa',
      shortName: 'Sonrisa',
    };
    await render({ clinic: SONRISA });

    const heroText = text(hero());
    expect(heroText).toContain('escoge tu horario en Sonrisa');
    expect(heroText).not.toMatch(/villadent/i);
  });

  it('keeps the hero subtext neutral when no clinic answered (S7)', async () => {
    await render({ clinic: null });

    const heroText = text(hero());
    expect(heroText).toContain(
      'Sin llamadas ni esperas: escoge tu horario, déjanos tu celular',
    );
    expect(heroText).not.toMatch(/villadent/i);
  });

  it('carries no clinic literal in its own source (S7)', () => {
    const source = readFileSync(
      join(resolve(process.cwd()), 'src/app/features/public/pages/landing-page.ts'),
      'utf8',
    );
    expect(source).not.toMatch(/villadent/i);
  });

  it('renders no eyebrow or kicker label and no "Paso N" scenario tags', async () => {
    await render();
    expect(el.querySelectorAll('[class*="uppercase"]').length).toBe(0);
    expect(text(el)).not.toContain('Paso ');
  });

  it('differentiates its two content sections instead of repeating the three-card mold', async () => {
    await render();
    const how = el.querySelector('[aria-labelledby="como-funciona"]') as HTMLElement;
    const team = el.querySelector('[aria-labelledby="equipo"]') as HTMLElement;
    expect(how).not.toBeNull();
    expect(team).not.toBeNull();
    // Neither section may render three identical bordered cards again.
    const cardMold = (section: HTMLElement) =>
      Array.from(section.querySelectorAll('li')).filter(
        (li) => /rounded-2xl/.test(li.className) && /\bborder\b/.test(li.className),
      );
    expect(cardMold(how).length).toBeLessThan(3);
    expect(cardMold(team).length).toBeLessThan(3);
    // The two sections use different layout families (a flow vs. a grid).
    expect(how.querySelector('ol')?.className).not.toBe(team.querySelector('ul')?.className);
  });

  it('renders each specialty once when the description matches, and keeps a distinct description', async () => {
    const [first, second] = DENTISTS;
    const description = 'Atención preventiva para toda la familia.';
    await render({
      dentists: [
        { ...first, description: first.specialty },
        { ...second, description },
      ],
    });

    const profiles = [...el.querySelectorAll('[aria-labelledby="equipo"] li')].map((li) =>
      [...li.querySelectorAll('span:not([aria-hidden]) > span')].map((label) => text(label)),
    );
    expect(profiles).toEqual([
      [first.name, first.specialty],
      [second.name, second.specialty, description],
    ]);
  });

  it('CP-RF11-12: opens an accessible dentist dialog from a card and returns focus on close', async () => {
    const [first, second] = DENTISTS;
    await render();

    const triggers = Array.from(
      el.querySelectorAll<HTMLButtonElement>('[aria-labelledby="equipo"] li button'),
    );
    expect(triggers.length).toBe(DENTISTS.length);

    // First card has no photo: the dialog must fall back to the initials plate.
    const trigger = triggers[0];
    trigger.focus();
    trigger.click();
    fixture.detectChanges();

    const dialog = el.querySelector('dialog[open]') as HTMLDialogElement;
    expect(dialog).not.toBeNull();
    const labelId = dialog.getAttribute('aria-labelledby');
    expect(labelId).not.toBeNull();
    expect(text(dialog.querySelector(`#${labelId}`)!)).toBe(first.name);
    expect(dialog.querySelector('img')).toBeNull();
    expect(text(dialog)).toContain(first.initials);
    expect(text(dialog)).toContain(first.specialty);
    for (const title of first.academicTitles ?? []) expect(text(dialog)).toContain(title);
    expect(text(dialog)).toContain(first.description);

    // Esc closes it (the native cancel event) and focus returns to the card.
    dialog.dispatchEvent(new Event('cancel', { cancelable: true }));
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();
    expect(el.querySelector('dialog[open]')).toBeNull();
    expect(document.activeElement).toBe(trigger);

    // Second card has a photo: the dialog shows it, and the close button closes.
    triggers[1].click();
    fixture.detectChanges();
    const photoDialog = el.querySelector('dialog[open]') as HTMLDialogElement;
    expect(photoDialog).not.toBeNull();
    expect(photoDialog.querySelector('img')?.getAttribute('src')).toBe(second.photoUrl);
    expect(text(photoDialog)).toContain(second.name);

    (photoDialog.querySelector('button[aria-label="Cerrar"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();
    expect(el.querySelector('dialog[open]')).toBeNull();
  });

  it('renders the decorative calendar check in the availability panel', async () => {
    await render();
    const icon = hero().querySelector('aside svg');
    expect(icon?.getAttribute('aria-hidden')).toBe('true');
    expect(icon?.querySelector('path[d]')).not.toBeNull();
  });

  /** Opening windows the panel must advertise for a weekday and for a Sunday. */
  const WEEKDAY_WINDOWS = [
    `${formatTime('08:00')} - ${formatTime('12:00')}`,
    `${formatTime('14:00')} - ${formatTime('18:00')}`,
  ];
  const SUNDAY_WINDOWS = [`${formatTime('08:00')} - ${formatTime('13:00')}`];

  /** Day label plus the windows advertised under it. */
  function panelDays(panel: HTMLElement): { label: string; windows: string[] }[] {
    return [...panel.querySelectorAll('li')].map((li) => {
      const [label, ...windows] = [...li.querySelectorAll('span')].map((span) => text(span));
      return { label, windows };
    });
  }

  /**
   * What the card prints, in order: the owner's correction is that a clinic with no
   * bookable slots gets the SAME card, so this is compared between both states.
   */
  function panelSignature(panel: HTMLElement) {
    return {
      headings: [...panel.querySelectorAll('h2')].map((heading) => text(heading)),
      days: panelDays(panel),
      pills: [...panel.querySelectorAll('li span.rounded-md')].map((pill) => pill.className),
      button: text(panel.querySelector('a[href="/agendar"]')!),
      whatsappLink: panel.querySelector('a[target="_blank"]') !== null,
    };
  }

  it('advertises each upcoming day with its opening windows instead of single slots', async () => {
    await render();
    const panel = hero().querySelector('aside') as HTMLElement;
    expect(panel).not.toBeNull();
    expect(text(panel)).toContain('Próximos horarios');

    // Wednesday 09:10 fixture: today, Thursday and Friday are the next working days.
    expect(panelDays(panel)).toEqual([
      { label: 'Hoy', windows: WEEKDAY_WINDOWS },
      { label: 'Jue', windows: WEEKDAY_WINDOWS },
      { label: 'Vie', windows: WEEKDAY_WINDOWS },
    ]);
  });

  it('shows an honest empty state when the agenda has no free slots and no schedule', async () => {
    await render({ availability: [], clinic: { ...VILLADENT, schedule: [] } });
    const panel = el.querySelector('aside') as HTMLElement;
    expect(text(panel)).toContain('Próximos horarios');
    expect(text(panel)).toContain('No hay cupos en los próximos días');
    // There is nothing to list, so the card keeps only its copy and its one heading.
    expect(panel.querySelector('ul')).toBeNull();
    expect(panel.querySelectorAll('h2').length).toBe(1);
  });

  /**
   * A clinic that was just created has no dentists and no procedures, so the API has no
   * free time to offer; the card then takes the windows of the next days it is open from
   * its own schedule (S2: the schedule is display only). The owner's correction: it must
   * be the SAME card — same title, same short labels, same pills, same button, and no
   * WhatsApp line — not a second presentation.
   */
  it('lists the next open days in the same slot card when the agenda has no free slots', async () => {
    await render({ availability: [] });
    const panel = hero().querySelector('aside') as HTMLElement;
    expect(text(panel)).toContain('Próximos horarios');
    expect(text(panel)).not.toContain('Horarios de atención');
    expect(text(panel)).not.toContain('No hay cupos');
    // Same short labels, order and horizon as the slot branch: today first, three days.
    expect(panelDays(panel)).toEqual([
      { label: 'Hoy', windows: WEEKDAY_WINDOWS },
      { label: 'Jue', windows: WEEKDAY_WINDOWS },
      { label: 'Vie', windows: WEEKDAY_WINDOWS },
    ]);
    expect(text(panel)).not.toMatch(/Lunes|Martes|Miércoles|Jueves|Viernes|Sábado|Domingo/);
    expect(text(panel.querySelector('a[href="/agendar"]')!)).toBe('Ver todos los horarios');
    // The WhatsApp line belongs to the failure fallback, never inside this card.
    expect(panel.querySelector('a[target="_blank"]')).toBeNull();
    expect(text(panel)).not.toContain('WhatsApp');
  });

  /**
   * The owner's correction in one assertion: a clinic with slots and a clinic without them
   * render the same card; only where the windows come from changes.
   */
  it('draws the same card with or without bookable slots, only the windows source changes', async () => {
    await render({ availability: [] });
    const withoutSlots = panelSignature(hero().querySelector('aside') as HTMLElement);
    fixture.destroy();
    TestBed.resetTestingModule();
    await render();
    const withSlots = panelSignature(hero().querySelector('aside') as HTMLElement);

    expect(withoutSlots).toEqual(withSlots);
    expect(withoutSlots.headings).toEqual(['Próximos horarios']);
    expect(withoutSlots.days[0].label).toBe('Hoy');
    expect(withoutSlots.pills.length).toBe(WEEKDAY_WINDOWS.length * 3);
    expect(withoutSlots.button).toBe('Ver todos los horarios');
    expect(withoutSlots.whatsappLink).toBe(false);
  });

  /**
   * S2/§6.1: with free time the card keeps advertising slots, and a clinic with no
   * WhatsApp number never gets a link pointing at an empty destination.
   */
  it('keeps listing free slots and renders no WhatsApp link when the clinic has no number', async () => {
    const NO_NUMBER: ClinicConfig = { ...VILLADENT, phone: '', whatsapp: '' };
    await render({ clinic: NO_NUMBER });
    const panel = hero().querySelector('aside') as HTMLElement;
    expect(text(panel)).toContain('Próximos horarios');
    expect(text(panel)).not.toContain('Horarios de atención');
    expect(panelDays(panel).map((day) => day.label)).toEqual(['Hoy', 'Jue', 'Vie']);
    expect(panel.querySelector('a[target="_blank"]')).toBeNull();
    expect(text(panel)).not.toContain('WhatsApp');
  });

  it('draws the schedule card with no WhatsApp link when the clinic has no number', async () => {
    const NO_NUMBER: ClinicConfig = { ...VILLADENT, phone: '', whatsapp: '' };
    await render({ availability: [], clinic: NO_NUMBER });
    const panel = hero().querySelector('aside') as HTMLElement;
    expect(text(panel)).toContain('Próximos horarios');
    expect(panelDays(panel).map((day) => day.label)).toEqual(['Hoy', 'Jue', 'Vie']);
    expect(panel.querySelector('a[target="_blank"]')).toBeNull();
    expect(text(panel)).not.toContain('WhatsApp');
    expect(text(panel.querySelector('a[href="/agendar"]')!)).toBe('Ver todos los horarios');
  });

  it('skips a closed Saturday in the lookahead and may advertise Sunday', async () => {
    // Friday 2026-10-16: the next days are Sat 17 (closed), Sun 18 and Mon 19.
    await render({ now: new Date(2026, 9, 16, 9, 10) });
    const panel = hero().querySelector('aside') as HTMLElement;
    const labels = Array.from(panel.querySelectorAll('li > span')).map((label) => text(label));
    expect(labels).toEqual(['Hoy', 'Dom', 'Lun']);
    expect(text(panel)).not.toContain('Sáb');
    // Sunday is one continuous morning, Monday goes back to the weekday windows.
    expect(panelDays(panel).map((day) => day.windows)).toEqual([
      WEEKDAY_WINDOWS,
      SUNDAY_WINDOWS,
      WEEKDAY_WINDOWS,
    ]);
  });
  it.each([{ catalogFailure: true }, { availabilityFailure: true }])(
    'shows a booking fallback instead of an empty agenda when loading fails: %j',
    async (failure) => {
      await render(failure);
      const panel = el.querySelector('aside')!;
      expect(text(panel)).toContain(
        'No pudimos cargar los horarios en este momento. Puedes agendar igual y elegir tu horario en el siguiente paso.',
      );
      expect(text(panel)).not.toContain('No hay cupos');
      expect(text(panel.querySelector('a[href="/agendar"]')!)).toBe('Ver todos los horarios');
    },
  );
  /**
   * The WhatsApp line stays where it is honest: the failure fallback (the load broke) and
   * the footer. The schedule card above never carries it, so the link is not in the card
   * while the clinic has windows to list.
   */
  it('links to WhatsApp from the availability error fallback and the footer', async () => {
    await render({ catalogFailure: true });
    const waUrl = whatsappLink(VILLADENT.whatsapp);
    for (const selector of ['aside', 'footer']) {
      const link = el.querySelector(`${selector} a[href="${waUrl}"]`);
      expect(link?.getAttribute('target')).toBe('_blank');
      expect(link?.getAttribute('rel')).toBe('noopener');
      if (selector === 'aside') expect(text(link!)).toBe('Escríbenos por WhatsApp');
    }
  });

  it('keeps the footer WhatsApp link while the card lists the schedule instead', async () => {
    await render({ availability: [] });
    const waUrl = whatsappLink(VILLADENT.whatsapp);
    expect(el.querySelector(`aside a[href="${waUrl}"]`)).toBeNull();
    expect(el.querySelector(`footer a[href="${waUrl}"]`)).not.toBeNull();
  });

  /**
   * The page publishes the contact data of the clinic it serves: a phone that is not the
   * WhatsApp number reaches the public site through the footer, and no other contact
   * block of the page duplicates it.
   */
  it('publishes the clinic phone in the footer when it differs from its WhatsApp number', async () => {
    await render({ clinic: { ...VILLADENT, phone: '+57 607 5550000' } });
    const footer = el.querySelector('footer') as HTMLElement;
    expect(text(footer)).toContain('Teléfono +57 607 5550000');
    expect(text(footer)).toContain('WhatsApp +57 314 4223133');
  });
  /**
   * S5: «Nuestro equipo» lists the active assistants beside the dentists. Each of them
   * opens her own sheet, and a card without a photo falls back to the initials plate.
   */
  it('CP-RF11-17: lists the assistants of «Nuestro equipo» with photo or initials and their own control', async () => {
    await render({ assistants: ASSISTANTS });
    const team = el.querySelector('[aria-labelledby="equipo"]') as HTMLElement;
    expect(team).not.toBeNull();

    const cards = Array.from(team.querySelectorAll('li'));
    expect(cards).toHaveLength(DENTISTS.length + ASSISTANTS.length);
    // One control per person: the dentists and the assistants are all buttons.
    expect(team.querySelectorAll('li button')).toHaveLength(DENTISTS.length + ASSISTANTS.length);

    const [withPhoto, noPhoto] = ASSISTANTS;
    const photoCard = cards.find((li) => text(li).includes(withPhoto.name)) as HTMLElement;
    expect(text(photoCard)).toContain(withPhoto.description);
    // S5: her cargo is its own line under the name.
    expect(text(photoCard)).toContain(withPhoto.position);
    expect(photoCard.querySelector('img')?.getAttribute('src')).toBe(withPhoto.photoUrl);
    expect(photoCard.querySelector('button')).not.toBeNull();

    const inkCard = cards.find((li) => text(li).includes(noPhoto.name)) as HTMLElement;
    expect(text(inkCard)).toContain(noPhoto.description);
    expect(text(inkCard)).toContain(noPhoto.position);
    expect(inkCard.querySelector('img')).toBeNull();
    expect(text(inkCard)).toContain(noPhoto.initials);
    expect(inkCard.querySelector('button')).not.toBeNull();
  });

  it('CP-RF11-18: opens the assistant sheet from her card and returns focus on close', async () => {
    const [withPhoto, noPhoto] = ASSISTANTS;
    await render({ assistants: ASSISTANTS });
    const team = el.querySelector('[aria-labelledby="equipo"]') as HTMLElement;

    const cardOf = (name: string) =>
      Array.from(team.querySelectorAll('li')).find((li) => text(li).includes(name)) as HTMLElement;

    const photoTrigger = cardOf(withPhoto.name).querySelector('button') as HTMLButtonElement;
    expect(photoTrigger.getAttribute('aria-haspopup')).toBe('dialog');
    photoTrigger.focus();
    photoTrigger.click();
    fixture.detectChanges();

    const dialog = el.querySelector('dialog[open]') as HTMLDialogElement;
    expect(dialog).not.toBeNull();
    const labelId = dialog.getAttribute('aria-labelledby');
    expect(text(dialog.querySelector(`#${labelId}`)!)).toBe(withPhoto.name);
    expect(dialog.querySelector('img')?.getAttribute('src')).toBe(withPhoto.photoUrl);
    expect(text(dialog)).toContain(withPhoto.description);
    // S5: the sheet shows her cargo under the name.
    expect(text(dialog)).toContain(withPhoto.position);

    dialog.dispatchEvent(new Event('cancel', { cancelable: true }));
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();
    expect(el.querySelector('dialog[open]')).toBeNull();
    expect(document.activeElement).toBe(photoTrigger);

    // The card without a photo opens her sheet too, with the initials plate.
    const inkTrigger = cardOf(noPhoto.name).querySelector('button') as HTMLButtonElement;
    inkTrigger.click();
    fixture.detectChanges();
    const inkDialog = el.querySelector('dialog[open]') as HTMLDialogElement;
    expect(inkDialog).not.toBeNull();
    expect(inkDialog.querySelector('img')).toBeNull();
    expect(text(inkDialog)).toContain(noPhoto.initials);
    expect(text(inkDialog)).toContain(noPhoto.description);
    expect(text(inkDialog)).toContain(noPhoto.position);
  });

  it('CP-RF11-17: keeps «Nuestro equipo» visible when only assistants answer', async () => {
    const [assistant] = ASSISTANTS;
    await render({ dentists: [], assistants: [assistant] });

    const team = el.querySelector('[aria-labelledby="equipo"]') as HTMLElement;
    expect(team).not.toBeNull();
    expect(text(team)).toContain(assistant.name);
    expect(text(team)).toContain(assistant.description);
    expect(team.querySelectorAll('li button')).toHaveLength(1);
  });

  it('omits the team section when neither dentists nor assistants are available', async () => {
    await render({ dentists: [], assistants: [] });
    expect(el.querySelector('[aria-labelledby="equipo"]')).toBeNull();
  });
});
