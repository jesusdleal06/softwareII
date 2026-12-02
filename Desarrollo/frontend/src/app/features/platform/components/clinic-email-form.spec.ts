import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ClinicEmailPayload } from '../../../core/api/api.types';
import { clickButton, settle, text, typeInto } from '../../../shared/testing/dom';
import { ClinicEmailForm, PASSWORD_NEVER_SHOWN_NOTICE } from './clinic-email-form';

describe('ClinicEmailForm', () => {
  async function open(
    inputs: { clinicName?: string; saving?: boolean; submitError?: string | null } = {},
  ): Promise<ComponentFixture<ClinicEmailForm>> {
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({ imports: [ClinicEmailForm] }).compileComponents();
    const fixture = TestBed.createComponent(ClinicEmailForm);
    fixture.componentRef.setInput('clinicName', inputs.clinicName ?? 'Clínica Demo Dos');
    if (inputs.saving !== undefined) fixture.componentRef.setInput('saving', inputs.saving);
    if (inputs.submitError !== undefined) fixture.componentRef.setInput('submitError', inputs.submitError);
    fixture.detectChanges();
    return fixture;
  }

  function el(fixture: ComponentFixture<ClinicEmailForm>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function field(fixture: ComponentFixture<ClinicEmailForm>, id: string): HTMLInputElement {
    return el(fixture).querySelector(`#${id}`) as HTMLInputElement;
  }

  function fill(fixture: ComponentFixture<ClinicEmailForm>, values: Record<string, string>): void {
    for (const [id, value] of Object.entries(values)) typeInto(field(fixture, id), value);
    fixture.detectChanges();
  }

  /** Everything `PUT /api/v1/platform/clinics/{id}/email` requires (ClinicEmailRequest). */
  const VALID: Record<string, string> = {
    'correo-servidor': 'smtp.gmail.com',
    'correo-puerto': '587',
    'correo-usuario': 'clinica@villadent.co',
    'correo-contrasena': 'abcd efgh ijkl mnop',
    'correo-remitente': 'citas@villadent.co',
  };

  function emitted(fixture: ComponentFixture<ClinicEmailForm>): ClinicEmailPayload[] {
    const payloads: ClinicEmailPayload[] = [];
    fixture.componentInstance.submitForm.subscribe((payload) => payloads.push(payload));
    return payloads;
  }

  it('says that the application password is never shown again and hides it while typing', async () => {
    const fixture = await open();

    expect(text(el(fixture))).toContain('Clínica Demo Dos');
    expect(text(el(fixture))).toContain(PASSWORD_NEVER_SHOWN_NOTICE);
    expect(field(fixture, 'correo-contrasena').type).toBe('password');
  });

  it('names every missing field with the wording of the backend', async () => {
    const fixture = await open();
    clickButton(el(fixture), 'Guardar credenciales');
    fixture.detectChanges();
    const body = text(el(fixture));

    expect(body).toContain('El servidor SMTP es obligatorio.');
    expect(body).toContain('El puerto SMTP es obligatorio.');
    expect(body).toContain('El usuario SMTP es obligatorio.');
    expect(body).toContain('La contraseña de aplicación es obligatoria.');
    expect(body).toContain('El remitente es obligatorio.');
  });

  it('rejects a port outside 1-65535 with the wording of the backend', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);

    for (const port of ['0', '65536', 'smtp']) {
      fill(fixture, { ...VALID, 'correo-puerto': port });
      clickButton(el(fixture), 'Guardar credenciales');
      await settle();
      expect(text(el(fixture))).toContain('El puerto SMTP debe estar entre 1 y 65535.');
    }

    expect(payloads).toEqual([]);
  });

  it('emits nothing while a field is rejected', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, { ...VALID, 'correo-servidor': '   ' });
    clickButton(el(fixture), 'Guardar credenciales');
    await settle();

    expect(payloads).toEqual([]);
  });

  it('emits the credentials with the port as a number and no sender name', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, VALID);
    clickButton(el(fixture), 'Guardar credenciales');
    await settle();

    expect(payloads).toEqual([
      {
        host: 'smtp.gmail.com',
        port: 587,
        user: 'clinica@villadent.co',
        secret: 'abcd efgh ijkl mnop',
        sender: 'citas@villadent.co',
        senderName: null,
      },
    ]);
  });

  it('sends the sender name when it is filled', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, { ...VALID, 'correo-remitente-nombre': '  Centro Odontológico Villadent  ' });
    clickButton(el(fixture), 'Guardar credenciales');
    await settle();

    expect(payloads[0]).toMatchObject({ senderName: 'Centro Odontológico Villadent' });
  });

  it('shows the message of the last save', async () => {
    const fixture = await open({ submitError: 'No se encontró la clínica.' });

    expect(text(el(fixture))).toContain('No se encontró la clínica.');
  });

  it('is a panel inside the clinic row, not a card inside a card', async () => {
    const fixture = await open();

    expect(el(fixture).querySelector('section.card')).toBeNull();
    expect(el(fixture).querySelector('.border-t')).not.toBeNull();
  });

  it('moves focus to the first invalid field instead of leaving it on the button', async () => {
    const fixture = await open();
    clickButton(el(fixture), 'Guardar credenciales');
    fixture.detectChanges();
    await settle();

    expect(document.activeElement?.id).toBe('correo-servidor');
  });

  it('marks the form busy while saving and offers a way to cancel', async () => {
    const fixture = await open({ saving: true });
    let cancelled = 0;
    fixture.componentInstance.cancelForm.subscribe(() => (cancelled += 1));

    expect(el(fixture).querySelector('form')?.getAttribute('aria-busy')).toBe('true');
    const cancel = Array.from(el(fixture).querySelectorAll('button')).find((button) =>
      text(button).includes('Cancelar'),
    ) as HTMLButtonElement;
    expect(cancel.disabled).toBe(true);

    fixture.componentRef.setInput('saving', false);
    fixture.detectChanges();
    cancel.click();
    expect(cancelled).toBe(1);
  });
});
