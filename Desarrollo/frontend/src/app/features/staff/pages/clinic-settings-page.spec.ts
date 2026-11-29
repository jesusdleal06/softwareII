import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { ApiError } from '../../../core/api/api-error';
import { ClinicApi } from '../../../core/api/clinic-api';
import { ClinicSettingsDto, UpdateClinicSettingsPayload } from '../../../core/api/api.types';
import { clickButton, settle, text, typeInto } from '../../../shared/testing/dom';
import { ClinicSettingsPage } from './clinic-settings-page';

/** The settings endpoint as the backend answers it (S8). */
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
    { dayOfWeek: 2, shifts: [] },
    { dayOfWeek: 3, shifts: [] },
    { dayOfWeek: 4, shifts: [] },
    { dayOfWeek: 5, shifts: [] },
    { dayOfWeek: 6, shifts: [] },
    { dayOfWeek: 7, shifts: [] },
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

/** Double of `ClinicApi`: plays the two endpoints and keeps the calls of the spec. */
class FakeClinicApi {
  settings: ClinicSettingsDto = SETTINGS;
  readonly saveClinicSettings = vi.fn(
    async (payload: UpdateClinicSettingsPayload): Promise<ClinicSettingsDto> => ({
      slug: 'villadent',
      ...payload,
    }),
  );

  async clinicSettings(): Promise<ClinicSettingsDto> {
    return this.settings;
  }
}

describe('ClinicSettingsPage', () => {
  let api: FakeClinicApi;

  beforeEach(() => {
    api = new FakeClinicApi();
    TestBed.configureTestingModule({ providers: [{ provide: ClinicApi, useValue: api }] });
  });

  async function open() {
    const fixture = TestBed.createComponent(ClinicSettingsPage);
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();
    return fixture;
  }

  function field(fixture: Awaited<ReturnType<typeof open>>, id: string): HTMLInputElement {
    return (fixture.nativeElement as HTMLElement).querySelector(`#${id}`) as HTMLInputElement;
  }

  it('loads the configuration of the clinic with its hours, reminders and privacy text', async () => {
    const fixture = await open();
    const el = fixture.nativeElement as HTMLElement;

    expect(text(el)).toContain('Configuración de la clínica');
    expect(text(el)).toContain('Identificador público: villadent');
    expect(field(fixture, 'config-nombre').value).toBe('Centro Odontológico Villadent');
    expect(field(fixture, 'config-turno-1-0-inicio').value).toBe('08:00');
    expect(field(fixture, 'config-recordatorio-dia-anterior').value).toBe('18:00');
    expect((el.querySelector('#config-privacidad') as HTMLTextAreaElement).value).toBe(
      'Tus datos se usan solo para gestionar la cita.',
    );
    expect(field(fixture, 'config-nombre').getAttribute('aria-invalid')).toBe('false');
  });

  it('reports a configuration that cannot be loaded without losing the screen', async () => {
    api.clinicSettings = async () => {
      throw new ApiError(500, null, 'No se pudo completar la solicitud.');
    };
    const fixture = await open();
    const el = fixture.nativeElement as HTMLElement;

    expect(text(el)).toContain('No pudimos cargar la configuración de la clínica. Intenta de nuevo.');
    expect(el.querySelector('form')).toBeNull();
  });

  // S8: a rejected value shows on its field, nothing is stored and no success is claimed.
  it('shows the field-level error of a rejected value and does not pretend to save', async () => {
    api.saveClinicSettings.mockRejectedValueOnce(
      new ApiError(400, 'VALIDATION_ERROR', 'El color primario debe tener el formato #RRGGBB.'),
    );
    const fixture = await open();
    const el = fixture.nativeElement as HTMLElement;

    typeInto(field(fixture, 'config-color-primario'), '#123abc');
    fixture.detectChanges();
    clickButton(el, 'Guardar cambios');
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();

    expect(api.saveClinicSettings).toHaveBeenCalledOnce();
    expect(text(el.querySelector('#config-color-primario-error') as HTMLElement)).toBe(
      'El color primario debe tener el formato #RRGGBB.',
    );
    expect(field(fixture, 'config-color-primario').value).toBe('#123abc');
    expect(el.querySelector('[role="status"]')).toBeNull();
    expect(text(el)).toContain('Tienes cambios sin guardar.');
    expect((el.querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBe(false);
  });

  it('saves the hours the auxiliary edited as the schedule structure and the read-only facts', async () => {
    const fixture = await open();

    typeInto(field(fixture, 'config-turno-1-0-inicio'), '09:00');
    fixture.detectChanges();
    clickButton(fixture.nativeElement as HTMLElement, 'Guardar cambios');
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();

    expect(api.saveClinicSettings).toHaveBeenCalledOnce();
    const payload = api.saveClinicSettings.mock.calls[0][0];
    expect(payload.schedule[0]).toEqual({
      dayOfWeek: 1,
      shifts: [{ name: 'Mañana', start: '09:00', end: '12:00' }],
    });
    expect(payload.schedule[6]).toEqual({ dayOfWeek: 7, shifts: [] });
    expect(payload.timeZone).toBe('America/Bogota');
    expect(payload.countryCode).toBe('CO');
    expect(payload.reminderTimes).toEqual({ dayBefore: '18:00', sameDay: '08:00' });
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="status"]')).not.toBeNull();
    expect(text(fixture.nativeElement as HTMLElement)).toContain(
      'Guardaste la configuración de la clínica.',
    );
  });

  it('blocks a save that misses a required value without calling the API', async () => {
    const fixture = await open();
    const el = fixture.nativeElement as HTMLElement;

    typeInto(field(fixture, 'config-nombre'), '');
    fixture.detectChanges();
    clickButton(el, 'Guardar cambios');
    fixture.detectChanges();
    await settle();
    fixture.detectChanges();

    expect(api.saveClinicSettings).not.toHaveBeenCalled();
    expect(text(el.querySelector('#config-nombre-error') as HTMLElement)).toBe(
      'El nombre de la clínica es obligatorio.',
    );
  });
});
