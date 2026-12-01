import { ComponentFixture, TestBed } from '@angular/core/testing';
import { DENTISTS, PROCEDURES } from '../../../shared/testing/fake-store';
import { STATUS_STYLES } from '../../../core/data/status-styles';
import { ClinicConfig } from '../../../core/clinic/clinic-config.service';
import { Appointment, Dentist, Procedure } from '../../../core/models';
import { makeAppointment } from '../../../core/testing/appointment.fixture';
import { text } from '../../../shared/testing/dom';
import { provideFakeClinicConfig, VILLADENT } from '../../../shared/testing/clinic-config.fixture';
import { DayAgenda } from './day-agenda';

const DAY = '2026-10-14';
const SATURDAY = '2026-10-17';
const SUNDAY = '2026-10-18';
const MONDAY = '2026-10-19';

/** Villadent's schedule with only the given weekdays closed; 1 = Monday … 7 = Sunday. */
function clinicClosedOn(...closedDays: number[]): ClinicConfig {
  return {
    ...VILLADENT,
    schedule: [1, 2, 3, 4, 5, 6, 7].map((dayOfWeek) => ({
      dayOfWeek,
      shifts: closedDays.includes(dayOfWeek)
        ? []
        : [{ name: 'Mañana', start: '08:00', end: '12:00' }],
    })),
  };
}

/** A 15-minute procedure, the shortest slot: its block is the smallest touch target. */
const SHORT_PROCEDURE: Procedure = { id: 'test-short', name: 'Revisión', durationMinutes: 15 };

function withShortProcedure<T>(run: () => T): T {
  (PROCEDURES as unknown as Procedure[]).push(SHORT_PROCEDURE);
  try {
    return run();
  } finally {
    (PROCEDURES as unknown as Procedure[]).pop();
  }
}

const APPOINTMENTS: Appointment[] = [
  // 08:30 Limpieza (30 min) → top (30 × 2.4) + 16 + 2 = 90px, height 72 − 4 = 68px.
  makeAppointment({
    id: 'a1',
    dentistId: 'd1',
    procedureId: 'p1',
    procedureName: 'Limpieza',
    durationMinutes: 30,
    time: '08:30',
    patientName: 'Gloria Mantilla',
  }),
  // 14:00 Exodoncia (60 min): the break is one 40px row instead of 2 h × 2.4,
  // so top (360 × 2.4) + 16 − 248 + 2 = 634px, height 144 − 4 = 140px.
  makeAppointment({
    id: 'a2',
    dentistId: 'd1',
    procedureId: 'p4',
    procedureName: 'Exodoncia',
    durationMinutes: 60,
    time: '14:00',
    patientName: 'Rosa Jaimes',
    patientPhone: '3135556677',
  }),
  makeAppointment({
    id: 'a3',
    dentistId: 'd3',
    procedureId: 'p3',
    procedureName: 'Endodoncia',
    durationMinutes: 30,
    time: '10:00',
    patientName: 'Luz Pérez',
    status: 'Cancelada',
  }),
];

describe('DayAgenda', () => {
  let fixture: ComponentFixture<DayAgenda>;
  let el: HTMLElement;
  let selected: Appointment[];

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideFakeClinicConfig()] });
  });

  /** Reloads the module double with another clinic: its schedule owns the closed days. */
  function withClinic(config: ClinicConfig): void {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideFakeClinicConfig(config)] });
  }

  function render(
    now = new Date(2026, 9, 14, 9, 10),
    input: {
      dentists?: readonly Dentist[];
      appointments?: readonly Appointment[];
      dateKey?: string;
      /** The traditional timeline is what the geometry tests pin, so they opt out. */
      compact?: boolean;
    } = {},
  ): void {
    fixture = TestBed.createComponent(DayAgenda);
    fixture.componentRef.setInput('dentists', input.dentists ?? DENTISTS);
    fixture.componentRef.setInput('appointments', input.appointments ?? APPOINTMENTS);
    fixture.componentRef.setInput('dateKey', input.dateKey ?? DAY);
    fixture.componentRef.setInput('compact', input.compact ?? false);
    fixture.componentRef.setInput('now', now);
    selected = [];
    fixture.componentInstance.selected.subscribe((a) => selected.push(a));
    fixture.detectChanges();
    el = fixture.nativeElement as HTMLElement;
  }

  function block(name: string): HTMLButtonElement {
    return el.querySelector(`button[aria-label^="${name},"]`) as HTMLButtonElement;
  }

  function columns(): NodeListOf<HTMLElement> {
    return el.querySelectorAll('[aria-label^="Agenda de "]');
  }

  /** Hour labels of the time axis, in order. */
  function axisLabels(): string[] {
    return Array.from(el.querySelectorAll('span.right-2')).map((label) => text(label));
  }

  function frame(): HTMLElement {
    return el.lastElementChild as HTMLElement;
  }

  const originalMatchMedia = window.matchMedia;

  function stubNarrow(matches: boolean): void {
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: () => ({ matches, addEventListener(): void {}, removeEventListener(): void {} }),
    });
  }

  afterEach(() => {
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: originalMatchMedia,
    });
  });

  it('renders one column per dentist with the hour axis', () => {
    render();
    const cols = columns();
    expect(Array.from(cols).map((c) => c.getAttribute('aria-label'))).toEqual([
      'Agenda de Dra. Laura Villamizar',
      'Agenda de Dr. Andrés Peña',
      'Agenda de Dra. Camila Ortiz',
    ]);
    expect((el.querySelector('.grid') as HTMLElement).style.gridTemplateColumns).toBe(
      '5rem repeat(3, minmax(0, 1fr))',
    );
    // 08:00-18:00 with the two hours of break compressed into a single 40px row:
    // 480 × 2.4 − 248 + 2 × 16 = 1224px.
    expect((cols[0] as HTMLElement).style.height).toBe('1224px');
    expect(text(el)).toContain('8:00 AM');
    expect(text(el)).toContain('6:00 PM');
    expect(el.querySelector('[data-testid="descanso"]')).not.toBeNull();
    expect(frame().style.maxWidth).toBe('');
  });

  it('collapses the lunch break into one compact row with its range', () => {
    render();
    const row = el.querySelector('[data-testid="descanso"]') as HTMLElement;
    // 12:00 is 240 min after the axis start: (240 × 2.4) + 16.
    expect(row.style.top).toBe('592px');
    // Two hours of break spend one row of 40px, not the 288px they take on the axis.
    expect(row.style.height).toBe('40px');
    expect(text(row)).toContain('Descanso');
    // The range sits in the hour axis, right-aligned like the other hour labels, and
    // without the meridiem the axis already names around it.
    const range = Array.from(row.querySelectorAll('span')).find((s) => text(s) === '12:00-2:00');
    expect(range).not.toBeUndefined();
    expect(range?.style.width).toBe('5rem');
    expect(range?.className).toContain('justify-end');
    // The word is centred on the whole table, not on one column.
    const word = Array.from(row.querySelectorAll('span')).find((s) => text(s) === 'Descanso');
    expect(word?.className).toContain('justify-center');
    expect(word?.className).toContain('inset-0');
    // One row for the whole agenda, never one badge per dentist.
    expect(el.querySelectorAll('[data-testid="descanso"]')).toHaveLength(1);
    for (const column of Array.from(columns())) {
      expect(text(column)).not.toContain('Descanso');
    }
    // The hours the break covers are stated by the row, not repeated on the axis.
    expect(axisLabels()).toEqual([
      '8:00 AM',
      '9:00 AM',
      '10:00 AM',
      '11:00 AM',
      '2:00 PM',
      '3:00 PM',
      '4:00 PM',
      '5:00 PM',
      '6:00 PM',
    ]);
  });

  it('positions and sizes each block by start time and duration', () => {
    render();
    const morning = block('Gloria Mantilla');
    expect(morning.style.top).toBe('90px');
    expect(morning.style.height).toBe('68px');
    const afternoon = block('Rosa Jaimes');
    expect(afternoon.style.top).toBe('634px');
    expect(afternoon.style.height).toBe('140px');
    expect(text(afternoon)).toContain('Exodoncia · 2:00 PM-3:00 PM');
    // Blocks of 100px or more also show the phone.
    expect(text(afternoon)).toContain('313 555 6677');
    expect(text(morning)).not.toContain('300 000 0000');
    expect(afternoon.getAttribute('aria-label')).toBe('Rosa Jaimes, Exodoncia, 2:00 PM, Pendiente');
  });

  it('separates the time range with a hyphen, never an en or em dash', () => {
    render();
    expect(text(block('Rosa Jaimes'))).toContain('Exodoncia · 2:00 PM-3:00 PM');
    expect(text(el)).not.toContain('–');
    expect(text(el)).not.toContain('—');
  });

  it('prints the status through the shared canon label, not the raw enum', () => {
    render();
    // Labels match the enum values today; this pins the canon as the single source.
    expect(text(block('Luz Pérez'))).toContain(STATUS_STYLES['Cancelada'].label);
    expect(block('Rosa Jaimes').getAttribute('aria-label')).toBe(
      `Rosa Jaimes, Exodoncia, 2:00 PM, ${STATUS_STYLES['Pendiente'].label}`,
    );
  });

  it('shows an empty state when the day has no appointments', () => {
    render(undefined, { dentists: [DENTISTS[0]], appointments: [] });
    expect(columns()).toHaveLength(0);
    expect(Array.from(frame().querySelectorAll('p'), text)).toEqual([
      'No hay citas para este día',
      'Cambia de fecha o registra una cita nueva.',
    ]);
    expect(frame().style.maxWidth).toBe('');
  });

  it('places each appointment in its dentist column', () => {
    render();
    const cols = columns();
    expect(cols[0].querySelectorAll('button')).toHaveLength(2);
    expect(cols[1].querySelectorAll('button')).toHaveLength(0);
    expect(cols[2].querySelectorAll('button')).toHaveLength(1);
  });

  it('keeps cancelled appointments visible, struck through', () => {
    render();
    const cancelled = block('Luz Pérez');
    expect(cancelled).not.toBeNull();
    expect(cancelled.className).toContain('line-through');
    expect(cancelled.className).toContain('bg-destructive/5');
    expect(text(cancelled)).toContain('Cancelada');
  });

  it('emits the selected appointment', () => {
    render();
    block('Rosa Jaimes').click();
    expect(selected.map((a) => a.id)).toEqual(['a2']);
  });

  it('keeps appointment blocks as plain buttons without listitem roles', () => {
    render();
    expect(el.querySelector('[role="listitem"]')).toBeNull();
    expect(el.querySelector('button[role]')).toBeNull();
    expect(block('Rosa Jaimes').tagName).toBe('BUTTON');
  });

  it('exposes each dentist column as a labelled group', () => {
    render();
    for (const column of Array.from(columns())) {
      expect(column.getAttribute('role')).toBe('group');
      expect(column.getAttribute('aria-label')).toBeTruthy();
    }
  });

  it('caps the populated singleton frame at the time axis plus the existing lane cap, borders included', () => {
    render(undefined, { dentists: [DENTISTS[0]] });
    expect((el.querySelector('.grid') as HTMLElement).style.gridTemplateColumns).toBe('5rem minmax(0, 30rem)');
    expect(text(frame())).toContain('8:00 AM');
    expect(text(frame())).toContain('6:00 PM');
    // The cap is the border-box width, so the frame never grows past its column.
    expect(frame().style.maxWidth).toBe('calc(2px + 35rem)');
    expect(frame().classList.contains('box-content')).toBe(false);
  });

  it('keeps a 15-minute block proportional while its touch area reaches 44px', () => {
    withShortProcedure(() => {
      const short = makeAppointment({
        id: 's1',
        dentistId: 'd1',
        procedureId: SHORT_PROCEDURE.id,
        procedureName: SHORT_PROCEDURE.name,
        durationMinutes: SHORT_PROCEDURE.durationMinutes,
        time: '09:00',
        patientName: 'Nicolás Ríos',
      });
      render(undefined, { appointments: [short] });
      const compact = block('Nicolás Ríos');
      // The visual block keeps its proportional height: 15 min × 2.4 − 4 = 32px.
      expect(compact.style.height).toBe('32px');
      // The interactive area grows 6px per side (after:-top-1.5/-bottom-1.5): 32 + 12 = 44px.
      expect(compact.className).toContain('after:-top-1.5');
      expect(compact.className).toContain('after:-bottom-1.5');
      // The button must not clip its own hit area: clipping lives on the inner wrapper.
      expect(compact.className).not.toContain('overflow-hidden');
      expect(6 + 6 + 32).toBeGreaterThanOrEqual(44);
    });
  });

  it('switches the visible dentist with toggle buttons reachable by keyboard', () => {
    stubNarrow(true);
    render();
    const group = el.querySelector('[aria-label="Odontólogo a mostrar"]') as HTMLElement;
    expect(group.getAttribute('role')).toBe('group');
    expect(group.querySelector('[role="tab"]')).toBeNull();
    const buttons = Array.from(group.querySelectorAll('button'));
    expect(buttons).toHaveLength(3);
    // Every option stays in the natural tab order (no roving tabindex).
    for (const button of buttons) {
      expect(button.getAttribute('tabindex')).toBeNull();
    }
    expect(buttons.map((b) => b.getAttribute('aria-pressed'))).toEqual(['true', 'false', 'false']);
    // Keyboard activation on a native button fires click: the pressed state follows.
    buttons[1].click();
    fixture.detectChanges();
    expect(buttons[1].getAttribute('aria-pressed')).toBe('true');
    const cols = columns();
    expect(cols).toHaveLength(1);
    expect(cols[0].getAttribute('aria-label')).toBe('Agenda de Dr. Andrés Peña');
  });

  it('also caps the frame when dentist toggles leave one visible lane', () => {
    stubNarrow(true);
    render();
    expect(columns()).toHaveLength(1);
    // The cap is the border-box width, so the frame never grows past its column.
    expect(frame().style.maxWidth).toBe('calc(2px + 35rem)');
    expect(frame().classList.contains('box-content')).toBe(false);
  });

  it('falls back to the first dentist when the visible one leaves the list', () => {
    stubNarrow(true);
    render();
    const buttons = Array.from(
      el.querySelectorAll<HTMLButtonElement>('[aria-label="Odontólogo a mostrar"] button'),
    );
    buttons[2].click();
    fixture.detectChanges();
    expect(columns()).toHaveLength(1);
    fixture.componentRef.setInput('dentists', [DENTISTS[0], DENTISTS[1]]);
    fixture.detectChanges();
    const cols = columns();
    expect(cols).toHaveLength(1);
    expect(cols[0].getAttribute('aria-label')).toBe('Agenda de Dra. Laura Villamizar');
  });

  it('draws the current-time line only on today within working hours', () => {
    render();
    const line = el.querySelector('.bg-destructive.h-0\\.5')?.parentElement as HTMLElement;
    // 09:10 → (70 × 2.4) + 16 = 184px.
    expect(line.style.top).toBe('184px');
    // Inside the break there is no working time to point at.
    render(new Date(2026, 9, 14, 13, 0));
    expect(el.querySelector('.bg-destructive.h-0\\.5')).toBeNull();
    render(new Date(2026, 9, 15, 9, 10));
    expect(el.querySelector('.bg-destructive.h-0\\.5')).toBeNull();
  });

  describe('compact view', () => {
    /** Hour labels and the break row, in the order they render. */
    function rows(): string[] {
      const table = el.querySelector('[data-testid="agenda-compacta"]') as HTMLElement;
      return Array.from(
        table.querySelectorAll('[data-testid="hora"], [data-testid="descanso"]'),
      ).map((node) => (node.hasAttribute('data-testid') && node.getAttribute('data-testid') === 'descanso'
        ? 'Descanso'
        : text(node)));
    }

    it('renders only the hours with an appointment, in order, with the break among them', () => {
      render(undefined, { compact: true });
      // 08:30 and 14:00 in d1, 10:00 in d3: three active hours plus the break at 12:00.
      expect(rows()).toEqual(['8:00 AM', '10:00 AM', 'Descanso', '2:00 PM']);
    });

    it('keeps one cell per dentist in every row, empty when that dentist has nothing', () => {
      render(undefined, { compact: true });
      const cells = Array.from(
        el.querySelectorAll('[role="group"][aria-label^="Citas de "]'),
      ) as HTMLElement[];
      // Three dentists × three active hours, empty cells included.
      expect(cells).toHaveLength(9);
      const empty = el.querySelector(
        '[aria-label="Citas de Dra. Laura Villamizar a las 10:00 AM"]',
      ) as HTMLElement;
      expect(empty.querySelectorAll('button')).toHaveLength(0);
      const busy = el.querySelector(
        '[aria-label="Citas de Dra. Camila Ortiz a las 10:00 AM"]',
      ) as HTMLElement;
      expect(busy.querySelectorAll('button')).toHaveLength(1);
    });

    it('draws each appointment as a card in its hour, without timeline geometry', () => {
      render(undefined, { compact: true });
      const cards = Array.from(
        el.querySelectorAll('[data-testid="agenda-compacta"] button[aria-label^="Rosa Jaimes,"]'),
      ) as HTMLButtonElement[];
      expect(cards).toHaveLength(1);
      expect(cards[0].className).not.toContain('absolute');
      expect(cards[0].style.top).toBe('');
      expect(text(cards[0])).toContain('Exodoncia · 2:00 PM-3:00 PM');
    });

    it('opens compact by default, with only the hours somebody works', () => {
      // No `compact` input: this is the component's own default.
      fixture = TestBed.createComponent(DayAgenda);
      fixture.componentRef.setInput('dentists', DENTISTS);
      fixture.componentRef.setInput('appointments', APPOINTMENTS);
      fixture.componentRef.setInput('dateKey', DAY);
      fixture.componentRef.setInput('now', new Date(2026, 9, 14, 9, 10));
      fixture.detectChanges();
      el = fixture.nativeElement as HTMLElement;
      expect(el.querySelector('[data-testid="agenda-compacta"]')).not.toBeNull();
      expect(columns()).toHaveLength(0);
    });

    it('renders the traditional timeline when the page turns the compact view off', () => {
      render(undefined, { compact: false });
      expect(el.querySelector('[data-testid="agenda-compacta"]')).toBeNull();
      expect(columns()).toHaveLength(3);
    });

    it('keeps the empty and closed states untouched', () => {
      render(undefined, { compact: true, appointments: [] });
      expect(el.querySelector('[data-testid="agenda-compacta"]')).toBeNull();
      expect(text(frame())).toContain('No hay citas para este día');
    });
  });

  it('uses the Sunday window for the axis and draws no lunch band', () => {    const sunday = makeAppointment({ id: 'su1', dentistId: 'd1', time: '12:30', patientName: 'Ana Beltrán' });
    render(undefined, { dateKey: SUNDAY, appointments: [sunday] });
    // 08:00-13:00: the afternoon is not part of the day.
    expect(axisLabels()).toEqual(['8:00 AM', '9:00 AM', '10:00 AM', '11:00 AM', '12:00 PM', '1:00 PM']);
    expect(text(el)).not.toContain('Descanso');
    // 300 min × 2.4 + 2 × 16 = 752px.
    expect((columns()[0] as HTMLElement).style.height).toBe('752px');
    // 12:30 → (270 × 2.4) + 16 + 2 = 666px; height 30 × 2.4 − 4 = 68px.
    expect(block('Ana Beltrán').style.top).toBe('666px');
    expect(block('Ana Beltrán').style.height).toBe('68px');
  });

  it('shows a closed state on Saturday instead of an empty grid', () => {
    render(undefined, { dateKey: SATURDAY, appointments: [], dentists: [DENTISTS[0]] });
    expect(columns()).toHaveLength(0);
    expect(text(frame())).toContain('La clínica no abre los sábados');
    expect(text(frame())).not.toContain('No hay citas para este día');
  });

  it('keeps already booked Saturday appointments visible on a closed day', () => {
    const legacy = makeAppointment({ id: 'sat1', dentistId: 'd1', time: '10:00', patientName: 'Rosa Jaimes' });
    render(undefined, { dateKey: SATURDAY, appointments: [legacy] });
    expect(block('Rosa Jaimes')).not.toBeNull();
    expect(block('Rosa Jaimes').style.top).toBe('306px');
    expect(text(el)).toContain('La clínica no abre los sábados');
  });

  // The banner named Saturday whatever day the clinic closes.
  it('names the weekday the clinic is actually closed on', () => {
    withClinic(clinicClosedOn(1)); // Monday closed.
    render(undefined, { dateKey: MONDAY, appointments: [], dentists: [DENTISTS[0]] });
    expect(text(frame())).toContain('La clínica no abre los lunes');
    expect(text(frame())).not.toContain('sábados');
    expect(text(frame())).not.toContain('No hay citas para este día');
  });

  it('names Sunday on a clinic that closes on Sunday', () => {
    withClinic(clinicClosedOn(7));
    const legacy = makeAppointment({ id: 'su1', dentistId: 'd1', time: '12:30', patientName: 'Ana Beltrán' });
    render(undefined, { dateKey: SUNDAY, appointments: [legacy] });
    expect(text(el)).toContain(
      'La clínica no abre los domingos: solo se muestran las citas ya agendadas.',
    );
    expect(block('Ana Beltrán')).not.toBeNull();
  });
});
