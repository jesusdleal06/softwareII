import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { CreateClinicPayload } from '../../../core/api/api.types';
import { AlertMessage } from '../../../shared/ui/alert-message';
import { BigButton } from '../../../shared/ui/big-button';
import { TextField } from '../../../shared/ui/field';

/**
 * Everything «Nueva clínica» asks for, which is exactly what
 * `POST /api/v1/platform/clinics` accepts (`CreateClinicRequest`): the identity of the
 * clinic and the account of its first auxiliary.
 */
export interface ClinicCreateFormValue {
  slug: string;
  name: string;
  shortName: string;
  timeZone: string;
  countryCode: string;
  appointmentPrefix: string;
  assistantName: string;
  assistantEmail: string;
  assistantPassword: string;
}

export interface ClinicCreateErrors {
  slug?: string;
  name?: string;
  shortName?: string;
  timeZone?: string;
  countryCode?: string;
  appointmentPrefix?: string;
  assistantName?: string;
  assistantEmail?: string;
  assistantPassword?: string;
}

/** Limits of the backend request record, kept in one place. */
export const MAX_CLINIC_SLUG_LENGTH = 63;
export const MAX_CLINIC_NAME_LENGTH = 150;
export const MAX_CLINIC_SHORT_NAME_LENGTH = 60;
export const MAX_COUNTRY_CODE_LENGTH = 4;
export const MAX_APPOINTMENT_PREFIX_LENGTH = 6;
export const MAX_ASSISTANT_NAME_LENGTH = 255;
export const MAX_ASSISTANT_EMAIL_LENGTH = 255;

/** `CreateClinicRequest.slug` pattern: lowercase, digits and inner hyphens. */
const SLUG_PATTERN = /^[a-z0-9]([a-z0-9-]*[a-z0-9])?$/;
/** `ProvisionClinicService.requireCountry`: an optional `+` and one to four digits. */
const COUNTRY_CODE_PATTERN = /^\+?\d{1,4}$/;

export function emptyClinicCreateForm(): ClinicCreateFormValue {
  return {
    slug: '',
    name: '',
    shortName: '',
    timeZone: '',
    countryCode: '',
    appointmentPrefix: '',
    assistantName: '',
    assistantEmail: '',
    assistantPassword: '',
  };
}

/**
 * Client-side rules, worded exactly as the backend words them, so a rejected value shows
 * the same message whether it was caught here or by the API.
 */
export function validateClinicCreate(form: ClinicCreateFormValue): ClinicCreateErrors {
  const errors: ClinicCreateErrors = {};

  const slug = form.slug.trim();
  if (!slug) errors.slug = 'El identificador de la clínica es obligatorio.';
  else if (slug.length > MAX_CLINIC_SLUG_LENGTH) {
    errors.slug = 'El identificador de la clínica no puede superar 63 caracteres.';
  } else if (!SLUG_PATTERN.test(slug)) {
    errors.slug = 'El identificador solo admite minúsculas, números y guiones.';
  }

  const name = form.name.trim();
  if (!name) errors.name = 'El nombre de la clínica es obligatorio.';
  else if (name.length > MAX_CLINIC_NAME_LENGTH) {
    errors.name = 'El nombre de la clínica no puede superar 150 caracteres.';
  }

  const shortName = form.shortName.trim();
  if (!shortName) errors.shortName = 'El nombre corto de la clínica es obligatorio.';
  else if (shortName.length > MAX_CLINIC_SHORT_NAME_LENGTH) {
    errors.shortName = 'El nombre corto no puede superar 60 caracteres.';
  }

  if (!form.timeZone.trim()) errors.timeZone = 'La zona horaria de la clínica es obligatoria.';

  const countryCode = form.countryCode.trim();
  if (!countryCode) errors.countryCode = 'El código de país de la clínica es obligatorio.';
  else if (countryCode.length > MAX_COUNTRY_CODE_LENGTH || !COUNTRY_CODE_PATTERN.test(countryCode)) {
    errors.countryCode = 'El código de país no es válido.';
  }

  const prefix = form.appointmentPrefix.trim();
  if (!prefix) errors.appointmentPrefix = 'El prefijo de la cita es obligatorio.';
  else if (prefix.length > MAX_APPOINTMENT_PREFIX_LENGTH) {
    errors.appointmentPrefix = 'El prefijo de la cita no puede superar 6 caracteres.';
  }

  const assistantName = form.assistantName.trim();
  if (!assistantName) errors.assistantName = 'El nombre del auxiliar es obligatorio.';
  else if (assistantName.length > MAX_ASSISTANT_NAME_LENGTH) {
    errors.assistantName = 'El nombre del auxiliar no puede superar 255 caracteres.';
  }

  const assistantEmail = form.assistantEmail.trim();
  if (!assistantEmail) errors.assistantEmail = 'El correo del auxiliar es obligatorio.';
  else if (assistantEmail.length > MAX_ASSISTANT_EMAIL_LENGTH) {
    errors.assistantEmail = 'El correo del auxiliar no puede superar 255 caracteres.';
  }

  if (!form.assistantPassword.trim()) {
    errors.assistantPassword = 'La contraseña del auxiliar es obligatoria.';
  }

  return errors;
}

/** Body of the POST, with every value trimmed as the backend stores it. */
export function toCreateClinicPayload(form: ClinicCreateFormValue): CreateClinicPayload {
  return {
    slug: form.slug.trim(),
    name: form.name.trim(),
    shortName: form.shortName.trim(),
    timeZone: form.timeZone.trim(),
    countryCode: form.countryCode.trim(),
    appointmentPrefix: form.appointmentPrefix.trim(),
    firstAssistant: {
      name: form.assistantName.trim(),
      email: form.assistantEmail.trim(),
      password: form.assistantPassword,
    },
  };
}

/**
 * «Nueva clínica» (S8): the slug, the name and the first auxiliary of a new clinic.
 *
 * Unlike the settings form this one keeps its own state, because it is always created
 * empty and never reloaded from the server; the page only learns about it through
 * `submitForm`, after the local rules pass.
 */
@Component({
  selector: 'app-clinic-create-form',
  imports: [TextField, BigButton, AlertMessage],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: `
    <section class="card flex flex-col gap-4">
      <div class="flex flex-col gap-1">
        <h2 class="text-lg font-semibold text-foreground">Nueva clínica</h2>
        <p class="text-sm text-muted-foreground text-pretty">
          La clínica queda activa al crearla, con el horario y las horas de recordatorio por
          defecto, y su primer auxiliar puede ingresar de inmediato.
        </p>
      </div>

      @if (submitError(); as message) {
        <p appAlertMessage>{{ message }}</p>
      }

      <form class="flex flex-col gap-4" novalidate (submit)="submit($event)">
        <div class="grid gap-4 sm:grid-cols-2">
          <app-text-field
            fieldId="nueva-slug"
            label="Identificador de la clínica"
            hint="Solo minúsculas, números y guiones; es el subdominio del sitio."
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_CLINIC_SLUG_LENGTH"
            [value]="value().slug"
            [error]="errors().slug"
            (valueChange)="set('slug', $event)"
          />
          <app-text-field
            fieldId="nueva-nombre"
            label="Nombre de la clínica"
            autocomplete="organization"
            [required]="true"
            [maxLength]="MAX_CLINIC_NAME_LENGTH"
            [value]="value().name"
            [error]="errors().name"
            (valueChange)="set('name', $event)"
          />
          <app-text-field
            fieldId="nueva-nombre-corto"
            label="Nombre corto"
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_CLINIC_SHORT_NAME_LENGTH"
            [value]="value().shortName"
            [error]="errors().shortName"
            (valueChange)="set('shortName', $event)"
          />
          <app-text-field
            fieldId="nueva-zona-horaria"
            label="Zona horaria"
            placeholder="America/Bogota"
            autocomplete="off"
            [required]="true"
            [value]="value().timeZone"
            [error]="errors().timeZone"
            (valueChange)="set('timeZone', $event)"
          />
          <app-text-field
            fieldId="nueva-codigo-pais"
            label="Código de país"
            placeholder="57"
            hint="Prefijo telefónico de la clínica."
            inputMode="tel"
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_COUNTRY_CODE_LENGTH"
            [value]="value().countryCode"
            [error]="errors().countryCode"
            (valueChange)="set('countryCode', $event)"
          />
          <app-text-field
            fieldId="nueva-prefijo"
            label="Prefijo de la cita"
            placeholder="VD"
            hint="Va delante del número de cada cita de la clínica."
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_APPOINTMENT_PREFIX_LENGTH"
            [value]="value().appointmentPrefix"
            [error]="errors().appointmentPrefix"
            (valueChange)="set('appointmentPrefix', $event)"
          />
        </div>

        <fieldset class="flex flex-col gap-4">
          <legend class="text-sm font-semibold text-foreground">Primer auxiliar</legend>
          <div class="grid gap-4 sm:grid-cols-2">
            <app-text-field
              fieldId="nueva-auxiliar-nombre"
              label="Nombre del auxiliar"
              autocomplete="off"
              [required]="true"
              [maxLength]="MAX_ASSISTANT_NAME_LENGTH"
              [value]="value().assistantName"
              [error]="errors().assistantName"
              (valueChange)="set('assistantName', $event)"
            />
            <app-text-field
              fieldId="nueva-auxiliar-correo"
              label="Correo del auxiliar"
              type="email"
              autocomplete="off"
              [required]="true"
              [maxLength]="MAX_ASSISTANT_EMAIL_LENGTH"
              [value]="value().assistantEmail"
              [error]="errors().assistantEmail"
              (valueChange)="set('assistantEmail', $event)"
            />
            <app-text-field
              fieldId="nueva-auxiliar-clave"
              label="Contraseña del auxiliar"
              type="password"
              autocomplete="new-password"
              hint="Con ella ingresa el auxiliar la primera vez."
              [required]="true"
              [value]="value().assistantPassword"
              [error]="errors().assistantPassword"
              (valueChange)="set('assistantPassword', $event)"
            />
          </div>
        </fieldset>

        <div class="flex flex-wrap items-center gap-3">
          <button type="submit" appBigButton size="md" [disabled]="saving()">
            {{ saving() ? 'Creando…' : 'Crear clínica' }}
          </button>
          <!-- Closing the form is the quiet action beside the one of the screen, and it is
               disabled while the request runs so an abandoned form never leaves a clinic
               the platform administrator no longer expects. -->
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
export class ClinicCreateForm {
  readonly saving = input(false);
  readonly submitError = input<string | null>(null);
  readonly submitForm = output<CreateClinicPayload>();
  /** The administrator no longer wants to create a clinic: the page closes this form. */
  readonly cancelForm = output<void>();

  protected readonly MAX_CLINIC_SLUG_LENGTH = MAX_CLINIC_SLUG_LENGTH;
  protected readonly MAX_CLINIC_NAME_LENGTH = MAX_CLINIC_NAME_LENGTH;
  protected readonly MAX_CLINIC_SHORT_NAME_LENGTH = MAX_CLINIC_SHORT_NAME_LENGTH;
  protected readonly MAX_COUNTRY_CODE_LENGTH = MAX_COUNTRY_CODE_LENGTH;
  protected readonly MAX_APPOINTMENT_PREFIX_LENGTH = MAX_APPOINTMENT_PREFIX_LENGTH;
  protected readonly MAX_ASSISTANT_NAME_LENGTH = MAX_ASSISTANT_NAME_LENGTH;
  protected readonly MAX_ASSISTANT_EMAIL_LENGTH = MAX_ASSISTANT_EMAIL_LENGTH;

  protected readonly value = signal<ClinicCreateFormValue>(emptyClinicCreateForm());
  protected readonly errors = signal<ClinicCreateErrors>({});

  protected set(field: keyof ClinicCreateFormValue, value: string): void {
    this.value.update((form) => ({ ...form, [field]: value }));
    // Typing in a field is the answer to its error; saving validates everything again.
    if (this.errors()[field]) {
      this.errors.update((errors) => {
        const next = { ...errors };
        delete next[field];
        return next;
      });
    }
  }

  protected cancel(): void {
    // While the POST is in flight the clinic is already being created, so there is
    // nothing left to cancel: the page closes the form when it succeeds.
    if (this.saving()) return;
    this.cancelForm.emit();
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.saving()) return;
    const errors = validateClinicCreate(this.value());
    this.errors.set(errors);
    if (Object.keys(errors).length > 0) return;
    this.submitForm.emit(toCreateClinicPayload(this.value()));
  }
}
