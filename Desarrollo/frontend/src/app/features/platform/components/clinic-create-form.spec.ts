import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CreateClinicPayload } from '../../../core/api/api.types';
import { clickButton, settle, text, typeInto } from '../../../shared/testing/dom';
import { ClinicCreateForm } from './clinic-create-form';

describe('ClinicCreateForm', () => {
  async function open(
    inputs: { saving?: boolean; submitError?: string | null } = {},
  ): Promise<ComponentFixture<ClinicCreateForm>> {
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({ imports: [ClinicCreateForm] }).compileComponents();
    const fixture = TestBed.createComponent(ClinicCreateForm);
    if (inputs.saving !== undefined) fixture.componentRef.setInput('saving', inputs.saving);
    if (inputs.submitError !== undefined) fixture.componentRef.setInput('submitError', inputs.submitError);
    fixture.detectChanges();
    return fixture;
  }

  function el(fixture: ComponentFixture<ClinicCreateForm>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function field(fixture: ComponentFixture<ClinicCreateForm>, id: string): HTMLInputElement {
    return el(fixture).querySelector(`#${id}`) as HTMLInputElement;
  }

  function fill(fixture: ComponentFixture<ClinicCreateForm>, values: Record<string, string>): void {
    for (const [id, value] of Object.entries(values)) typeInto(field(fixture, id), value);
    fixture.detectChanges();
  }

  /** Everything `POST /api/v1/platform/clinics` requires (CreateClinicRequest). */
  const VALID: Record<string, string> = {
    'nueva-slug': 'demo-dos',
    'nueva-nombre': 'Clínica Demo Dos',
    'nueva-nombre-corto': 'Demo Dos',
    'nueva-zona-horaria': 'America/Bogota',
    'nueva-codigo-pais': '57',
    'nueva-prefijo': 'D2',
    'nueva-auxiliar-nombre': 'Auxiliar Demo',
    'nueva-auxiliar-correo': 'auxiliar@demo-dos.co',
    'nueva-auxiliar-clave': 'clave-segura',
  };

  function emitted(fixture: ComponentFixture<ClinicCreateForm>): CreateClinicPayload[] {
    const payloads: CreateClinicPayload[] = [];
    fixture.componentInstance.submitForm.subscribe((payload) => payloads.push(payload));
    return payloads;
  }

  it('asks for the clinic and its first auxiliary, naming each field', async () => {
    const fixture = await open();
    const body = text(el(fixture));

    expect(body).toContain('Nueva clínica');
    expect(body).toContain('Identificador de la clínica');
    expect(body).toContain('Nombre de la clínica');
    expect(body).toContain('Nombre corto');
    expect(body).toContain('Zona horaria');
    expect(body).toContain('Código de país');
    expect(body).toContain('Prefijo de la cita');
    expect(body).toContain('Nombre del auxiliar');
    expect(body).toContain('Correo del auxiliar');
    expect(body).toContain('Contraseña del auxiliar');
  });

  it('names every missing field with the wording of the backend', async () => {
    const fixture = await open();
    clickButton(el(fixture), 'Crear clínica');
    fixture.detectChanges();
    const body = text(el(fixture));

    expect(body).toContain('El identificador de la clínica es obligatorio.');
    expect(body).toContain('El nombre de la clínica es obligatorio.');
    expect(body).toContain('El nombre corto de la clínica es obligatorio.');
    expect(body).toContain('La zona horaria de la clínica es obligatoria.');
    expect(body).toContain('El código de país de la clínica es obligatorio.');
    expect(body).toContain('El prefijo de la cita es obligatorio.');
    expect(body).toContain('El nombre del auxiliar es obligatorio.');
    expect(body).toContain('El correo del auxiliar es obligatorio.');
    expect(body).toContain('La contraseña del auxiliar es obligatoria.');
  });

  it('rejects a slug outside the backend pattern and a country code that is not a prefix', async () => {
    const fixture = await open();
    fill(fixture, { 'nueva-slug': 'Demo_Dos', 'nueva-codigo-pais': 'Colombia' });
    clickButton(el(fixture), 'Crear clínica');
    fixture.detectChanges();
    const body = text(el(fixture));

    expect(body).toContain('El identificador solo admite minúsculas, números y guiones.');
    expect(body).toContain('El código de país no es válido.');
  });

  it('emits nothing while a field is rejected', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, { ...VALID, 'nueva-nombre': '   ' });
    clickButton(el(fixture), 'Crear clínica');
    await settle();

    expect(payloads).toEqual([]);
  });

  it('emits the payload the create endpoint accepts, trimmed', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, { ...VALID, 'nueva-nombre': '  Clínica Demo Dos  ' });
    clickButton(el(fixture), 'Crear clínica');
    await settle();

    expect(payloads).toEqual([
      {
        slug: 'demo-dos',
        name: 'Clínica Demo Dos',
        shortName: 'Demo Dos',
        timeZone: 'America/Bogota',
        countryCode: '57',
        appointmentPrefix: 'D2',
        firstAssistant: {
          name: 'Auxiliar Demo',
          email: 'auxiliar@demo-dos.co',
          password: 'clave-segura',
        },
      },
    ]);
  });

  it('shows the message of a creation the backend rejected', async () => {
    const fixture = await open({
      submitError: 'Ya existe una clínica con ese identificador.',
    });

    expect(text(el(fixture))).toContain('Ya existe una clínica con ese identificador.');
  });

  it('blocks the button while the clinic is being created', async () => {
    const fixture = await open({ saving: true });
    const button = el(fixture).querySelector('button[type="submit"]') as HTMLButtonElement;

    expect(button.textContent).toContain('Creando…');
    expect(button.disabled).toBe(true);
  });

  it('offers «Cancelar» beside «Crear clínica» and reports it without emitting a payload', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    let cancelled = 0;
    fixture.componentInstance.cancelForm.subscribe(() => (cancelled += 1));

    const actions = Array.from(el(fixture).querySelectorAll('button')).map((button) => text(button));
    expect(actions).toEqual(['Crear clínica', 'Cancelar']);

    fill(fixture, VALID);
    clickButton(el(fixture), 'Cancelar');
    await settle();

    expect(cancelled).toBe(1);
    expect(payloads).toEqual([]);
  });
});
