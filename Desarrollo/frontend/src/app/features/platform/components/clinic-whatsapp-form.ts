import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { ClinicWhatsAppPayload } from '../../../core/api/api.types';
import { AlertMessage } from '../../../shared/ui/alert-message';
import { BigButton } from '../../../shared/ui/big-button';
import { TextField } from '../../../shared/ui/field';
import { focusFirstInvalid } from '../../../shared/ui/focus-first-invalid';

/** Text the form always shows so nobody waits for a token the screen will never show again. */
export const TOKEN_NEVER_SHOWN_NOTICE =
  'El token no se vuelve a mostrar después de guardar: si necesitas cambiarlo, escribe uno nuevo.';

/** Everything `PUT /api/v1/platform/clinics/{id}/whatsapp` accepts (`ClinicWhatsAppRequest`). */
export interface ClinicWhatsAppFormValue {
  phoneNumberId: string;
  businessNumber: string;
  token: string;
  reminderTemplate: string;
  confirmationTemplate: string;
  verificationTemplate: string;
  templateLanguage: string;
}

export interface ClinicWhatsAppErrors {
  phoneNumberId?: string;
  businessNumber?: string;
  token?: string;
  reminderTemplate?: string;
  confirmationTemplate?: string;
  verificationTemplate?: string;
  templateLanguage?: string;
}

export const MAX_PHONE_NUMBER_ID_LENGTH = 40;
export const MAX_BUSINESS_NUMBER_LENGTH = 20;
export const MAX_TEMPLATE_LENGTH = 100;
export const MAX_TEMPLATE_LANGUAGE_LENGTH = 10;

/** Language the backend stores when the request leaves it empty (`SaveClinicWhatsAppCredentialsService`). */
export const DEFAULT_TEMPLATE_LANGUAGE = 'es';

/** A secret is never pre-filled: the stored token cannot be read back from the API. */
export function emptyClinicWhatsAppForm(): ClinicWhatsAppFormValue {
  return {
    phoneNumberId: '',
    businessNumber: '',
    token: '',
    reminderTemplate: '',
    confirmationTemplate: '',
    verificationTemplate: '',
    templateLanguage: DEFAULT_TEMPLATE_LANGUAGE,
  };
}

/** Client-side rules, worded exactly as the backend words them. */
export function validateClinicWhatsApp(form: ClinicWhatsAppFormValue): ClinicWhatsAppErrors {
  const errors: ClinicWhatsAppErrors = {};

  const phoneNumberId = form.phoneNumberId.trim();
  if (!phoneNumberId) {
    errors.phoneNumberId = 'El identificador del número de WhatsApp es obligatorio.';
  } else if (phoneNumberId.length > MAX_PHONE_NUMBER_ID_LENGTH) {
    errors.phoneNumberId = 'El identificador del número no puede superar 40 caracteres.';
  }

  const businessNumber = form.businessNumber.trim();
  if (!businessNumber) errors.businessNumber = 'El número de negocio es obligatorio.';
  else if (businessNumber.length > MAX_BUSINESS_NUMBER_LENGTH) {
    errors.businessNumber = 'El número de negocio no puede superar 20 caracteres.';
  }

  if (!form.token.trim()) errors.token = 'El token de WhatsApp es obligatorio.';

  const reminderTemplate = form.reminderTemplate.trim();
  if (!reminderTemplate) {
    errors.reminderTemplate = 'La plantilla de recordatorio es obligatoria.';
  } else if (reminderTemplate.length > MAX_TEMPLATE_LENGTH) {
    errors.reminderTemplate = 'La plantilla no puede superar 100 caracteres.';
  }

  const confirmationTemplate = form.confirmationTemplate.trim();
  if (!confirmationTemplate) {
    errors.confirmationTemplate = 'La plantilla de confirmación es obligatoria.';
  } else if (confirmationTemplate.length > MAX_TEMPLATE_LENGTH) {
    errors.confirmationTemplate = 'La plantilla no puede superar 100 caracteres.';
  }

  if (form.verificationTemplate.trim().length > MAX_TEMPLATE_LENGTH) {
    errors.verificationTemplate = 'La plantilla de verificación no puede superar 100 caracteres.';
  }
  if (form.templateLanguage.trim().length > MAX_TEMPLATE_LANGUAGE_LENGTH) {
    errors.templateLanguage = 'El idioma no puede superar 10 caracteres.';
  }

  return errors;
}

/** Body of the PUT; the optional values travel as null when they were left empty. */
export function toClinicWhatsAppPayload(form: ClinicWhatsAppFormValue): ClinicWhatsAppPayload {
  return {
    phoneNumberId: form.phoneNumberId.trim(),
    businessNumber: form.businessNumber.trim(),
    // The token is sent exactly as typed and is never stored in the page.
    token: form.token,
    reminderTemplate: form.reminderTemplate.trim(),
    confirmationTemplate: form.confirmationTemplate.trim(),
    verificationTemplate: form.verificationTemplate.trim() || null,
    templateLanguage: form.templateLanguage.trim() || DEFAULT_TEMPLATE_LANGUAGE,
  };
}

/**
 * WhatsApp credentials of one clinic (S8). The screen is the only place the token is
 * typed: `ClinicWhatsAppResponse` has no token field, and this form is created empty
 * every time it opens, so a saved token can never be read or shown again.
 */
@Component({
  selector: 'app-clinic-whatsapp-form',
  imports: [TextField, BigButton, AlertMessage],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: `
    <section class="flex flex-col gap-4 border-t border-border pt-4">
      <div class="flex flex-col gap-1">
        <h2 class="text-lg font-semibold text-foreground">Credenciales de WhatsApp</h2>
        <p class="text-sm text-muted-foreground text-pretty">
          Cuenta de Meta de {{ clinicName() }}; con estas credenciales salen los recordatorios
          de sus citas.
        </p>
      </div>

      @if (submitError(); as message) {
        <p appAlertMessage>{{ message }}</p>
      }

      <form
        class="flex flex-col gap-4"
        novalidate
        [attr.aria-busy]="saving() ? 'true' : null"
        (submit)="submit($event)"
      >
        <div class="grid gap-4 sm:grid-cols-2">
          <app-text-field
            fieldId="whatsapp-numero-id"
            label="Identificador del número de WhatsApp"
            hint="El phone number id que entrega Meta."
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_PHONE_NUMBER_ID_LENGTH"
            [value]="value().phoneNumberId"
            [error]="errors().phoneNumberId"
            (valueChange)="set('phoneNumberId', $event)"
          />
          <app-text-field
            fieldId="whatsapp-negocio"
            label="Número de negocio"
            placeholder="573001112233"
            inputMode="tel"
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_BUSINESS_NUMBER_LENGTH"
            [value]="value().businessNumber"
            [error]="errors().businessNumber"
            (valueChange)="set('businessNumber', $event)"
          />
          <app-text-field
            fieldId="whatsapp-token"
            label="Token de WhatsApp"
            type="password"
            autocomplete="new-password"
            [hint]="TOKEN_NEVER_SHOWN_NOTICE"
            [required]="true"
            [value]="value().token"
            [error]="errors().token"
            (valueChange)="set('token', $event)"
          />
          <app-text-field
            fieldId="whatsapp-plantilla"
            label="Plantilla de recordatorio"
            placeholder="recordatorio_cita"
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_TEMPLATE_LENGTH"
            [value]="value().reminderTemplate"
            [error]="errors().reminderTemplate"
            (valueChange)="set('reminderTemplate', $event)"
          />
          <app-text-field
            fieldId="whatsapp-plantilla-confirmacion"
            label="Plantilla de confirmación"
            placeholder="confirmacion_cita"
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_TEMPLATE_LENGTH"
            [value]="value().confirmationTemplate"
            [error]="errors().confirmationTemplate"
            (valueChange)="set('confirmationTemplate', $event)"
          />
          <app-text-field
            fieldId="whatsapp-plantilla-verificacion"
            label="Plantilla de verificación"
            placeholder="verificacion_telefono"
            autocomplete="off"
            [maxLength]="MAX_TEMPLATE_LENGTH"
            [value]="value().verificationTemplate"
            [error]="errors().verificationTemplate"
            (valueChange)="set('verificationTemplate', $event)"
          />
          <app-text-field
            fieldId="whatsapp-idioma"
            label="Idioma de las plantillas"
            placeholder="es"
            autocomplete="off"
            [maxLength]="MAX_TEMPLATE_LANGUAGE_LENGTH"
            [value]="value().templateLanguage"
            [error]="errors().templateLanguage"
            (valueChange)="set('templateLanguage', $event)"
          />
        </div>

        <div class="flex flex-wrap items-center gap-3">
          <button type="submit" appBigButton size="md" [disabled]="saving()">
            {{ saving() ? 'Guardando…' : 'Guardar credenciales' }}
          </button>
          <button
            type="button"
            appBigButton
            variant="secondary"
            size="md"
            [disabled]="saving()"
            (click)="cancel()"
          >
            Cancelar
          </button>
        </div>
      </form>
    </section>
  `,
})
export class ClinicWhatsAppForm {
  readonly clinicName = input.required<string>();
  readonly saving = input(false);
  readonly submitError = input<string | null>(null);
  readonly submitForm = output<ClinicWhatsAppPayload>();
  /** The administrator no longer wants to edit these credentials. */
  readonly cancelForm = output<void>();

  protected readonly TOKEN_NEVER_SHOWN_NOTICE = TOKEN_NEVER_SHOWN_NOTICE;
  protected readonly MAX_PHONE_NUMBER_ID_LENGTH = MAX_PHONE_NUMBER_ID_LENGTH;
  protected readonly MAX_BUSINESS_NUMBER_LENGTH = MAX_BUSINESS_NUMBER_LENGTH;
  protected readonly MAX_TEMPLATE_LENGTH = MAX_TEMPLATE_LENGTH;
  protected readonly MAX_TEMPLATE_LANGUAGE_LENGTH = MAX_TEMPLATE_LANGUAGE_LENGTH;

  protected readonly value = signal<ClinicWhatsAppFormValue>(emptyClinicWhatsAppForm());
  protected readonly errors = signal<ClinicWhatsAppErrors>({});

  protected set(field: keyof ClinicWhatsAppFormValue, value: string): void {
    this.value.update((form) => ({ ...form, [field]: value }));
    if (this.errors()[field]) {
      this.errors.update((errors) => {
        const next = { ...errors };
        delete next[field];
        return next;
      });
    }
  }

  protected cancel(): void {
    if (this.saving()) return;
    this.cancelForm.emit();
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.saving()) return;
    const errors = validateClinicWhatsApp(this.value());
    this.errors.set(errors);
    if (Object.keys(errors).length > 0) {
      focusFirstInvalid(event.currentTarget as HTMLElement);
      return;
    }
    this.submitForm.emit(toClinicWhatsAppPayload(this.value()));
  }
}
