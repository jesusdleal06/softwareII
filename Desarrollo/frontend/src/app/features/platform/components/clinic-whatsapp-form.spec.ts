import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ClinicWhatsAppPayload } from '../../../core/api/api.types';
import { clickButton, settle, text, typeInto } from '../../../shared/testing/dom';
import { ClinicWhatsAppForm } from './clinic-whatsapp-form';

describe('ClinicWhatsAppForm', () => {
  async function open(
    inputs: { clinicName?: string; saving?: boolean; submitError?: string | null } = {},
  ): Promise<ComponentFixture<ClinicWhatsAppForm>> {
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({ imports: [ClinicWhatsAppForm] }).compileComponents();
    const fixture = TestBed.createComponent(ClinicWhatsAppForm);
    fixture.componentRef.setInput('clinicName', inputs.clinicName ?? 'Clínica Demo Dos');
    if (inputs.saving !== undefined) fixture.componentRef.setInput('saving', inputs.saving);
    if (inputs.submitError !== undefined) fixture.componentRef.setInput('submitError', inputs.submitError);
    fixture.detectChanges();
    return fixture;
  }

  function el(fixture: ComponentFixture<ClinicWhatsAppForm>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function field(fixture: ComponentFixture<ClinicWhatsAppForm>, id: string): HTMLInputElement {
    return el(fixture).querySelector(`#${id}`) as HTMLInputElement;
  }

  function fill(fixture: ComponentFixture<ClinicWhatsAppForm>, values: Record<string, string>): void {
    for (const [id, value] of Object.entries(values)) typeInto(field(fixture, id), value);
    fixture.detectChanges();
  }

  /** Everything `PUT /api/v1/platform/clinics/{id}/whatsapp` requires (ClinicWhatsAppRequest). */
  const VALID: Record<string, string> = {
    'whatsapp-numero-id': '1234567890',
    'whatsapp-negocio': '573001112233',
    'whatsapp-token': 'EAAB-secreto',
    'whatsapp-plantilla': 'recordatorio_cita',
    'whatsapp-plantilla-confirmacion': 'confirmacion_cita',
  };

  function emitted(fixture: ComponentFixture<ClinicWhatsAppForm>): ClinicWhatsAppPayload[] {
    const payloads: ClinicWhatsAppPayload[] = [];
    fixture.componentInstance.submitForm.subscribe((payload) => payloads.push(payload));
    return payloads;
  }

  it('says that the token is never shown again after saving', async () => {
    const fixture = await open();

    expect(text(el(fixture))).toContain('Clínica Demo Dos');
    expect(text(el(fixture))).toContain(
      'El token no se vuelve a mostrar después de guardar: si necesitas cambiarlo, escribe uno nuevo.',
    );
    // A secret is typed, so the control never shows it on screen.
    expect(field(fixture, 'whatsapp-token').type).toBe('password');
  });

  it('names every missing field with the wording of the backend', async () => {
    const fixture = await open();
    clickButton(el(fixture), 'Guardar credenciales');
    fixture.detectChanges();
    const body = text(el(fixture));

    expect(body).toContain('El identificador del número de WhatsApp es obligatorio.');
    expect(body).toContain('El número de negocio es obligatorio.');
    expect(body).toContain('El token de WhatsApp es obligatorio.');
    expect(body).toContain('La plantilla de recordatorio es obligatoria.');
    expect(body).toContain('La plantilla de confirmación es obligatoria.');
  });

  it('rejects a confirmation template longer than 100 characters', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, { ...VALID, 'whatsapp-plantilla-confirmacion': 'c'.repeat(101) });
    clickButton(el(fixture), 'Guardar credenciales');
    await settle();

    expect(text(el(fixture))).toContain('La plantilla no puede superar 100 caracteres.');
    expect(payloads).toEqual([]);
  });

  it('emits nothing while a field is rejected', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, { ...VALID, 'whatsapp-plantilla': '   ' });
    clickButton(el(fixture), 'Guardar credenciales');
    await settle();

    expect(payloads).toEqual([]);
  });

  it('emits the credentials with the Spanish template language by default', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, VALID);
    clickButton(el(fixture), 'Guardar credenciales');
    await settle();

    expect(payloads).toEqual([
      {
        phoneNumberId: '1234567890',
        businessNumber: '573001112233',
        token: 'EAAB-secreto',
        reminderTemplate: 'recordatorio_cita',
        confirmationTemplate: 'confirmacion_cita',
        verificationTemplate: null,
        templateLanguage: 'es',
      },
    ]);
  });

  it('sends the verification template and the language when they are filled', async () => {
    const fixture = await open();
    const payloads = emitted(fixture);
    fill(fixture, {
      ...VALID,
      'whatsapp-plantilla-verificacion': 'verificacion_telefono',
      'whatsapp-idioma': 'es_CO',
    });
    clickButton(el(fixture), 'Guardar credenciales');
    await settle();

    expect(payloads[0]).toMatchObject({
      verificationTemplate: 'verificacion_telefono',
      templateLanguage: 'es_CO',
    });
  });

  it('shows the message of a number already used by another clinic', async () => {
    const fixture = await open({
      submitError: 'Ese número de WhatsApp ya está registrado en otra clínica.',
    });

    expect(text(el(fixture))).toContain(
      'Ese número de WhatsApp ya está registrado en otra clínica.',
    );
  });

  it('starts every secret empty, so a reopened form never repeats the token', async () => {
    const fixture = await open();

    expect(field(fixture, 'whatsapp-token').value).toBe('');
    expect(field(fixture, 'whatsapp-numero-id').value).toBe('');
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

    expect(document.activeElement?.id).toBe('whatsapp-numero-id');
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
