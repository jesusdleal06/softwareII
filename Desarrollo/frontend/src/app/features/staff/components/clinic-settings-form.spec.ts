import { TestBed } from '@angular/core/testing';
import { ClinicSettingsDto } from '../../../core/api/api.types';
import { text, typeInto } from '../../../shared/testing/dom';
import {
  ClinicSettingsErrors,
  ClinicSettingsForm,
  ClinicSettingsFormValue,
  clinicSettingsToForm,
} from './clinic-settings-form';

/** The settings endpoint as the backend answers it (S8), Monday to Friday plus Sunday. */
const SETTINGS: ClinicSettingsDto = {
  slug: 'villadent',
  name: 'Centro Odontológico Villadent',
  shortName: 'Villadent',
  address: 'Cra. 10 #21-14, Villa Del Rosario',
  phone: '+57 314 4223133',
  whatsapp: '+57 314 4223133',
  timeZone: 'America/Bogota',
  countryCode: 'CO',
  schedule: [
    { dayOfWeek: 1, shifts: [{ name: 'Mañana', start: '08:00', end: '12:00' }] },
    { dayOfWeek: 2, shifts: [{ name: 'Mañana', start: '08:00', end: '12:00' }] },
    { dayOfWeek: 3, shifts: [] },
    { dayOfWeek: 4, shifts: [] },
    { dayOfWeek: 5, shifts: [] },
    { dayOfWeek: 6, shifts: [] },
    { dayOfWeek: 7, shifts: [{ name: 'Mañana', start: '08:00', end: '13:00' }] },
  ],
  branding: {
    logoUrl: 'https://res.cloudinary.com/agendapro/villadent.png',
    logoDarkUrl: null,
    primaryColor: '#0f766e',
    siteDescription: 'Odontología familiar en Villa del Rosario.',
  },
  privacyPolicy: 'Tus datos se usan solo para gestionar la cita.',
  reminderTimes: { dayBefore: '18:00', sameDay: '08:00' },
};

describe('ClinicSettingsForm', () => {
  /** Buttons carry their label in `aria-label`, so the icon-only ones are found this way. */
  function click(root: HTMLElement, label: string): void {
    const button = root.querySelector(`button[aria-label="${label}"]`) as HTMLButtonElement;
    button.click();
  }

  function submit(root: HTMLElement): void {
    (root.querySelector('button[type="submit"]') as HTMLButtonElement).click();
  }

  function render(
    value: ClinicSettingsFormValue = clinicSettingsToForm(SETTINGS),
    errors: ClinicSettingsErrors = {},
  ) {
    const fixture = TestBed.createComponent(ClinicSettingsForm);
    fixture.componentRef.setInput('value', value);
    fixture.componentRef.setInput('errors', errors);
    fixture.detectChanges();
    return fixture;
  }

  function field(fixture: ReturnType<typeof render>, id: string): HTMLInputElement {
    return (fixture.nativeElement as HTMLElement).querySelector(`#${id}`) as HTMLInputElement;
  }

  it('shows the identity, contact, hours, reminders, brand and privacy of the clinic', () => {
    const fixture = render();
    const el = fixture.nativeElement as HTMLElement;

    expect(field(fixture, 'config-nombre').value).toBe('Centro Odontológico Villadent');
    expect(field(fixture, 'config-nombre-corto').value).toBe('Villadent');
    expect(field(fixture, 'config-direccion').value).toBe('Cra. 10 #21-14, Villa Del Rosario');
    expect(field(fixture, 'config-telefono').value).toBe('+57 314 4223133');

    expect(text(el)).toContain('Lunes');
    expect(text(el)).toContain('Domingo');
    expect(field(fixture, 'config-turno-1-0-nombre').value).toBe('Mañana');
    expect(field(fixture, 'config-turno-1-0-inicio').value).toBe('08:00');
    expect(field(fixture, 'config-turno-1-0-fin').value).toBe('12:00');
    expect(field(fixture, 'config-recordatorio-dia-anterior').value).toBe('18:00');
    expect(field(fixture, 'config-recordatorio-mismo-dia').value).toBe('08:00');
    expect(field(fixture, 'config-logo').value).toBe('https://res.cloudinary.com/agendapro/villadent.png');
    expect(field(fixture, 'config-color-primario').value).toBe('#0f766e');
    expect(field(fixture, 'config-descripcion-sitio').value).toBe(
      'Odontología familiar en Villa del Rosario.',
    );
    expect((el.querySelector('#config-privacidad') as HTMLTextAreaElement).value).toBe(
      'Tus datos se usan solo para gestionar la cita.',
    );
  });

  // The hours are a structure, never free text: a new boundary keeps `dayOfWeek` and the shift.
  it('edits one opening window as the schedule structure the public contract exposes', () => {
    const fixture = render();
    const emitted: ClinicSettingsFormValue[] = [];
    fixture.componentInstance.valueChange.subscribe((value) => emitted.push(value));

    typeInto(field(fixture, 'config-turno-1-0-inicio'), '09:00');

    expect(emitted).toHaveLength(1);
    expect(emitted[0].schedule[0]).toEqual({
      dayOfWeek: 1,
      shifts: [{ name: 'Mañana', start: '09:00', end: '12:00' }],
    });
    expect(emitted[0].schedule[1]).toEqual(SETTINGS.schedule[1]);
  });

  it('adds and removes a window of a day', () => {
    const fixture = render();
    const el = fixture.nativeElement as HTMLElement;
    const emitted: ClinicSettingsFormValue[] = [];
    fixture.componentInstance.valueChange.subscribe((value) => emitted.push(value));

    click(el, 'Agregar turno el lunes');
    expect(emitted[0].schedule[0].shifts).toEqual([
      { name: 'Mañana', start: '08:00', end: '12:00' },
      { name: '', start: '', end: '' },
    ]);

    // The form has no state of its own: the page feeds the value it emitted back in.
    fixture.componentRef.setInput('value', emitted[0]);
    fixture.detectChanges();

    click(el, 'Quitar el turno 2 del lunes');
    expect(emitted[1].schedule[0].shifts).toEqual([{ name: 'Mañana', start: '08:00', end: '12:00' }]);
  });

  it('shows the message of a rejected value on its own field', () => {
    const fixture = render(clinicSettingsToForm(SETTINGS), {
      primaryColor: 'El color primario debe tener el formato #RRGGBB.',
    });
    const el = fixture.nativeElement as HTMLElement;

    const alert = el.querySelector('#config-color-primario-error') as HTMLElement;
    expect(text(alert)).toBe('El color primario debe tener el formato #RRGGBB.');
    expect(field(fixture, 'config-color-primario').getAttribute('aria-invalid')).toBe('true');
    expect(field(fixture, 'config-nombre').getAttribute('aria-invalid')).toBe('false');
  });

  it('marks a closed day and reports it in Spanish', () => {
    const fixture = render();
    const monday = (fixture.nativeElement as HTMLElement).querySelector(
      '[aria-labelledby="config-horario"]',
    ) as HTMLElement;
    expect(text(monday)).toContain('Cerrado');
  });

  it('asks to save and reports the changes that are not stored yet', () => {
    const fixture = TestBed.createComponent(ClinicSettingsForm);
    fixture.componentRef.setInput('value', clinicSettingsToForm(SETTINGS));
    fixture.componentRef.setInput('dirty', true);
    fixture.detectChanges();
    const submitted = vi.fn();
    fixture.componentInstance.submitForm.subscribe(submitted);

    expect(text(fixture.nativeElement as HTMLElement)).toContain('Tienes cambios sin guardar.');
    submit(fixture.nativeElement as HTMLElement);
    expect(submitted).toHaveBeenCalledOnce();
  });

  it('says it is saving and cannot be sent twice meanwhile', () => {
    const fixture = TestBed.createComponent(ClinicSettingsForm);
    fixture.componentRef.setInput('value', clinicSettingsToForm(SETTINGS));
    fixture.componentRef.setInput('saving', true);
    fixture.detectChanges();
    const submitted = vi.fn();
    fixture.componentInstance.submitForm.subscribe(submitted);
    const button = (fixture.nativeElement as HTMLElement).querySelector(
      'button[type="submit"]',
    ) as HTMLButtonElement;

    expect(text(button)).toBe('Guardando…');
    expect(button.disabled).toBe(true);
    button.click();
    expect(submitted).not.toHaveBeenCalled();
  });
});
