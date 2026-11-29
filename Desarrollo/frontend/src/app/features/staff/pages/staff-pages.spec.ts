import { computed, Provider, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../../app.routes';
import { ClinicApi } from '../../../core/api/clinic-api';
import { ClinicSettingsDto } from '../../../core/api/api.types';
import {
  ClinicConfig,
  ClinicConfigService,
  ClinicStatus,
} from '../../../core/clinic/clinic-config.service';
import { Session } from '../../../core/models';
import { makeAppointment } from '../../../core/testing/appointment.fixture';
import { CLOCK } from '../../../core/services/tokens';
import { provideFakeClinicConfig } from '../../../shared/testing/clinic-config.fixture';
import { clickButton, getByText, settle, text } from '../../../shared/testing/dom';
import { createFakeStore, provideFakeStore } from '../../../shared/testing/fake-store';
import { ASSISTANT_SESSION, DENTIST_SESSION } from '../../../shared/testing/session';

import '../layout/staff-shell';
import './agenda-page';
import './login-page';
import './access-denied-page';
import './clinic-settings-page';

const NOW = new Date(2026, 9, 14, 9, 10);

/** `GET/PUT /api/v1/clinic/settings` (S8), with the whole week the backend always answers. */
const CLINIC_SETTINGS: ClinicSettingsDto = {
  slug: 'villadent',
  name: 'Centro Odontológico Villadent',
  shortName: 'Villadent',
  address: 'Cra. 10 #21-14, Villa Del Rosario',
  phone: '+57 314 4223133',
  whatsapp: '+57 314 4223133',
  timeZone: 'America/Bogota',
  countryCode: 'CO',
  schedule: [1, 2, 3, 4, 5, 6, 7].map((dayOfWeek) => ({ dayOfWeek, shifts: [] })),
  branding: { logoUrl: null, logoDarkUrl: null, primaryColor: null, siteDescription: null },
  privacyPolicy: null,
  reminderTimes: { dayBefore: '18:00', sameDay: '08:00' },
};

/** The settings screen reads its own endpoints, so the panel spec answers them here. */
const CLINIC_API = {
  clinicSettings: async () => CLINIC_SETTINGS,
  saveClinicSettings: async () => CLINIC_SETTINGS,
};

const APPOINTMENTS = [
  makeAppointment({ id: 'c1', code: 'VD-1046', patientName: 'Gloria Inés Mantilla', dentistId: 'd1', date: '2026-10-14', time: '08:30' }),
  makeAppointment({ id: 'c2', code: 'VD-1047', patientName: 'Sebastián Gómez', dentistId: 'd2', date: '2026-10-14', time: '10:00' }),
  makeAppointment({ id: 'c3', code: 'VD-1048', patientName: 'Hernando Ariza', dentistId: 'd3', date: '2026-10-14', time: '11:00' }),
  makeAppointment({ id: 'c9', code: 'VD-1049', patientName: 'Rosa Elvira Jaimes', dentistId: 'd1', date: '2026-10-14', time: '14:00', procedureId: 'p4', procedureName: 'Exodoncia', durationMinutes: 60 }),
  makeAppointment({ id: 'c10', code: 'VD-1050', patientName: 'María Fernanda Ruiz', dentistId: 'd1', date: '2026-10-15', time: '09:00' }),
  makeAppointment({ id: 'c11', code: 'VD-1051', patientName: 'Jorge Salazar', dentistId: 'd2', date: '2026-10-15', time: '10:00' }),
  makeAppointment({ id: 'c12', code: 'VD-1052', patientName: 'Lucía Prada', dentistId: 'd3', date: '2026-10-15', time: '11:00' }),
];

describe('staff pages', () => {
  let harness: RouterTestingHarness;

  /**
   * The platform host (S8): the app initializer finds no clinic because there is none,
   * and the screens of the panel are the site there.
   */
  const PLATFORM_HOST: Provider[] = [
    {
      provide: ClinicConfigService,
      useValue: {
        clinic: signal<ClinicConfig | null>(null).asReadonly(),
        status: signal<ClinicStatus>('platform').asReadonly(),
        slug: computed(() => null),
        load: async () => null,
      },
    },
  ];

  async function open(
    url: string,
    session?: Session,
    extraProviders: Provider[] = [],
  ): Promise<HTMLElement> {
    const store = createFakeStore({ now: NOW, session: session ?? null, appointments: APPOINTMENTS.map((a) => ({ ...a })) });
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        { provide: CLOCK, useValue: () => new Date(NOW) },
        provideFakeStore(store),
        provideFakeClinicConfig(),
        ...extraProviders,
        { provide: ClinicApi, useValue: CLINIC_API },
      ],
    });
    harness = await RouterTestingHarness.create(url);
    await settle();
    harness.detectChanges();
    return harness.fixture.nativeElement as HTMLElement;
  }

  it('renders the login page with the public header and footer', async () => {
    const el = await open('/ingreso');
    expect(text(el)).toContain('Ingreso del personal');
    expect(el.querySelector('header')).not.toBeNull();
    expect(el.querySelector('footer')).not.toBeNull();
    expect((el.querySelector('main > div') as HTMLElement).classList).toContain('max-w-5xl');
  });

  // S10: a session closed by the clinic lands here with a short, neutral message.
  it('S10: explains a session closed by the clinic without naming one', async () => {
    const el = await open('/ingreso?motivo=clinica');
    expect(text(el.querySelector('[role="status"]') as HTMLElement)).toBe(
      'Cerramos tu sesión porque pertenece a otra clínica.',
    );
    expect(text(el)).toContain('Ingreso del personal');
  });

  it('S10: shows no closed-session notice on a plain visit to the login', async () => {
    const el = await open('/ingreso');
    expect(el.querySelector('[role="status"]')).toBeNull();
  });

  // S8: a platform host has no clinic, so the login keeps the product chrome only. The
  // clinic footer would print the contact and the opening hours of a clinic that does
  // not exist there (and a WhatsApp link to nowhere).
  it('S8: opens the login on the platform host without the clinic footer', async () => {
    const el = await open('/ingreso', undefined, PLATFORM_HOST);
    expect(text(el)).toContain('Ingreso del personal');
    expect(el.querySelector('#login-email')).not.toBeNull();
    expect(el.querySelector('#login-password')).not.toBeNull();
    expect(el.querySelector('header')).not.toBeNull();
    expect(el.querySelector('footer')).toBeNull();
  });

  it('explains the denied route and links to the role screen', async () => {
    const el = await open('/acceso-denegado?ruta=%2Fpanel%2Freportes', DENTIST_SESSION);
    expect(text(el)).toContain('Acceso denegado');
    expect((el.querySelector('main > div') as HTMLElement).classList).toContain('max-w-5xl');
    expect(text(el)).toContain(
      'Tu rol no tiene permiso para ver esta sección (/panel/reportes). Si crees que es un error, comunícate con la administración.',
    );
    expect(getByText(el, 'a', 'Ir a mi agenda').getAttribute('href')).toBe('/panel/mi-agenda');
    expect(getByText(el, 'a', 'Volver al inicio').getAttribute('href')).toBe('/');
  });

  it('points anonymous visitors of the denied page to the login', async () => {
    const el = await open('/acceso-denegado');
    expect(text(el)).toContain('Tu rol no tiene permiso para ver esta sección. Si crees');
    expect(getByText(el, 'a', 'Ir al ingreso del personal').getAttribute('href')).toBe('/ingreso');
  });

  it('CP-RF11-08: sends the assistant away from the dentist profile and hides its link', async () => {
    const el = await open('/panel/mi-perfil', ASSISTANT_SESSION);
    expect(text(el)).toContain('Acceso denegado');
    expect(text(el)).toContain('(/panel/mi-perfil)');
    const links = Array.from(el.querySelectorAll('nav a')).map((a) => text(a));
    expect(links).not.toContain('Mi perfil');
  });

  it('CP-RF11-08: shows «Mi perfil» to the dentist and opens the page', async () => {
    const el = await open('/panel/mi-perfil', DENTIST_SESSION);
    expect(getByText(el, 'nav a', 'Mi perfil').getAttribute('href')).toBe('/panel/mi-perfil');
    expect(text(el)).toContain('Primer nombre');
    const firstName = el.querySelector('#perfil-primer-nombre') as HTMLInputElement;
    expect(firstName.value).toBe('Laura');
  });

  // S8: «Configuración de la clínica» is the auxiliary's own screen, at its own route.
  it('S8: opens «Configuración de la clínica» for the assistant', async () => {
    const el = await open('/panel/configuracion', ASSISTANT_SESSION);
    expect(text(el)).toContain('Configuración de la clínica');
    expect(text(el)).toContain('Identificador público: villadent');
    expect(text(el)).toContain('Horario de atención');
    expect(text(el)).toContain('Texto de privacidad');
  });

  it('S8: keeps the clinic configuration away from the dentist', async () => {
    const el = await open('/panel/configuracion', DENTIST_SESSION);
    expect(text(el)).toContain('Acceso denegado');
    expect(text(el)).toContain('(/panel/configuracion)');
  });

  it('shows the full agenda with every dentist and the day count', async () => {
    const el = await open('/panel/agenda', ASSISTANT_SESSION);
    expect(text(el)).toContain('Agenda del día');
    expect(text(el)).toContain('4 citas registradas.');
    expect((el.querySelector('app-agenda-page') as HTMLElement).classList).toContain('gap-6');
    expect(el.querySelectorAll('[aria-label^="Agenda de "]')).toHaveLength(3);
    expect(text(el.querySelector('[aria-label="Leyenda de estados"]') as HTMLElement)).toBe(
      'Pendiente Confirmada Reprogramada Atendida No asistió Cancelada',
    );

    const filter = el.querySelector('#filtro-dentista') as HTMLSelectElement;
    filter.value = 'd2';
    filter.dispatchEvent(new Event('change'));
    harness.detectChanges();
    await settle();
    harness.detectChanges();
    expect(el.querySelectorAll('[aria-label^="Agenda de "]')).toHaveLength(1);
    expect(el.querySelector('[aria-label^="Agenda de "]')?.getAttribute('aria-label')).toBe(
      'Agenda de Dr. Andrés Peña',
    );
  });

  it('filters the day appointments by dentist', async () => {
    const el = await open('/panel/agenda', ASSISTANT_SESSION);
    expect(text(el)).toContain('4 citas registradas.');
    const filter = el.querySelector('#filtro-dentista') as HTMLSelectElement;
    filter.value = 'd2';
    filter.dispatchEvent(new Event('change'));
    harness.detectChanges();
    await settle();
    harness.detectChanges();
    expect(text(el)).toContain('1 cita registrada.');
    expect(text(el)).toContain('Sebastián Gómez');
    expect(text(el)).not.toContain('Rosa Elvira Jaimes');
    expect(text(el)).not.toContain('Gloria Inés Mantilla');
    filter.value = '';
    filter.dispatchEvent(new Event('change'));
    harness.detectChanges();
    await settle();
    harness.detectChanges();
    expect(text(el)).toContain('4 citas registradas.');
    expect(text(el)).toContain('Rosa Elvira Jaimes');
  });

  it('opens the appointment detail and the manual booking panel', async () => {
    const el = await open('/panel/agenda', ASSISTANT_SESSION);
    (el.querySelector('button[aria-label^="Rosa Elvira Jaimes,"]') as HTMLButtonElement).click();
    harness.detectChanges();
    await settle();
    harness.detectChanges();
    expect(text(el)).toContain('Cita VD-1049');
    (el.querySelector('dialog [aria-label="Cerrar"]') as HTMLButtonElement).click();
    harness.detectChanges();
    expect(text(el)).not.toContain('Cita VD-1049');

    clickButton(el, 'Nueva cita manual');
    harness.detectChanges();
    await settle();
    harness.detectChanges();
    expect(text(el.querySelector('dialog') as HTMLElement)).toContain(
      'Para solicitudes recibidas por llamada o WhatsApp.',
    );
  });

  it('guides the dentist to change dates without suggesting appointment creation', async () => {
    const el = await open('/panel/mi-agenda', DENTIST_SESSION);
    const page = el.querySelector('app-my-agenda-page') as HTMLElement;
    const timeline = page.querySelector('app-day-agenda') as HTMLElement;
    const list = page.querySelector('[aria-labelledby="lista-pacientes"]') as HTMLElement;
    expect(list.querySelector('button')).not.toBeNull();

    for (let day = 0; day < 2; day++) {
      (page.querySelector('[aria-label="Día siguiente"]') as HTMLButtonElement).click();
      harness.detectChanges();
      await settle();
      harness.detectChanges();
    }

    expect(Array.from(timeline.querySelectorAll('p'), text)).toEqual([
      'No hay citas para este día',
      'Cambia de fecha.',
    ]);
    expect(timeline.querySelector('button')).toBeNull();
    expect(text(list)).toBe('Pacientes del día (0 por atender) No tienes citas este día.');
    expect(list.querySelector('button')).toBeNull();
    expect(text(page)).not.toContain('Nueva cita manual');
  });

  it('moves the agenda to the next day', async () => {
    const el = await open('/panel/agenda', ASSISTANT_SESSION);
    (el.querySelector('[aria-label="Día siguiente"]') as HTMLButtonElement).click();
    harness.detectChanges();
    await settle();
    harness.detectChanges();
    expect(text(el)).toContain('jueves 15 de octubre de 2026');
    expect(text(el)).toContain('3 citas registradas.');
  });
});
