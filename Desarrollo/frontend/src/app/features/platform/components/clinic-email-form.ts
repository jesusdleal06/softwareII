import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { ClinicEmailPayload } from '../../../core/api/api.types';
import { AlertMessage } from '../../../shared/ui/alert-message';
import { BigButton } from '../../../shared/ui/big-button';
import { TextField } from '../../../shared/ui/field';
import { focusFirstInvalid } from '../../../shared/ui/focus-first-invalid';

/** Text the form always shows so nobody waits for a secret the screen will never show again. */
export const PASSWORD_NEVER_SHOWN_NOTICE =
  'El secreto no se vuelve a mostrar después de guardar: si necesitas cambiarlo, escribe uno nuevo.';

/** Everything `PUT /api/v1/platform/clinics/{id}/email` accepts (`ClinicEmailRequest`). */
export interface ClinicEmailFormValue {
  host: string;
  port: string;
  user: string;
  secret: string;
  sender: string;
  senderName: string;
}

export interface ClinicEmailErrors {
  host?: string;
  port?: string;
  user?: string;
  secret?: string;
  sender?: string;
  senderName?: string;
}

export const MAX_EMAIL_HOST_LENGTH = 255;
export const MAX_EMAIL_USER_LENGTH = 255;
export const MAX_EMAIL_SENDER_LENGTH = 255;
export const MAX_EMAIL_SENDER_NAME_LENGTH = 120;
export const MIN_SMTP_PORT = 1;
export const MAX_SMTP_PORT = 65535;

/** The application password is never pre-filled: the stored secret cannot be read back. */
export function emptyClinicEmailForm(): ClinicEmailFormValue {
  return {
    host: '',
    port: '',
    user: '',
    secret: '',
    sender: '',
    senderName: '',
  };
}

/** Client-side rules, worded exactly as the backend words them. */
export function validateClinicEmail(form: ClinicEmailFormValue): ClinicEmailErrors {
  const errors: ClinicEmailErrors = {};

  const host = form.host.trim();
  if (!host) {
    errors.host = 'El servidor SMTP es obligatorio.';
  } else if (host.length > MAX_EMAIL_HOST_LENGTH) {
    errors.host = 'El servidor SMTP no puede superar 255 caracteres.';
  }

  const port = form.port.trim();
  if (!port) {
    errors.port = 'El puerto SMTP es obligatorio.';
  } else if (!isSmtpPort(port)) {
    errors.port = 'El puerto SMTP debe estar entre 1 y 65535.';
  }

  const user = form.user.trim();
  if (!user) {
    errors.user = 'El usuario SMTP es obligatorio.';
  } else if (user.length > MAX_EMAIL_USER_LENGTH) {
    errors.user = 'El usuario SMTP no puede superar 255 caracteres.';
  }

  if (!form.secret.trim()) errors.secret = 'La contraseña de aplicación es obligatoria.';

  const sender = form.sender.trim();
  if (!sender) {
    errors.sender = 'El remitente es obligatorio.';
  } else if (sender.length > MAX_EMAIL_SENDER_LENGTH) {
    errors.sender = 'El remitente no puede superar 255 caracteres.';
  }

  if (form.senderName.trim().length > MAX_EMAIL_SENDER_NAME_LENGTH) {
    errors.senderName = 'El nombre del remitente no puede superar 120 caracteres.';
  }

  return errors;
}

/** Body of the PUT; the sender name travels as null when it was left empty. */
export function toClinicEmailPayload(form: ClinicEmailFormValue): ClinicEmailPayload {
  return {
    host: form.host.trim(),
    port: Number(form.port.trim()),
    user: form.user.trim(),
    // The application password is sent exactly as typed and is never stored in the page.
    secret: form.secret,
    sender: form.sender.trim(),
    senderName: form.senderName.trim() || null,
  };
}

/** A whole number inside the range a TCP port allows. */
function isSmtpPort(value: string): boolean {
  if (!/^\d+$/.test(value)) return false;
  const port = Number(value);
  return port >= MIN_SMTP_PORT && port <= MAX_SMTP_PORT;
}

/**
 * SMTP mailbox of one clinic (S4). It is the mailbox identity mail leaves through —
 * account verification and the second factor — while reminders keep going out by
 * WhatsApp. The screen is the only place the application password is typed:
 * `ClinicEmailResponse` has no secret field and this form is created empty every time
 * it opens, so a stored secret can never be read or shown again.
 */
@Component({
  selector: 'app-clinic-email-form',
  imports: [TextField, BigButton, AlertMessage],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: `
    <section class="flex flex-col gap-4 border-t border-border pt-4">
      <div class="flex flex-col gap-1">
        <h2 class="text-lg font-semibold text-foreground">Correo de identidad</h2>
        <p class="text-sm text-muted-foreground text-pretty">
          Buzón SMTP de {{ clinicName() }}; por aquí salen la verificación de cuentas y el
          segundo factor. Los recordatorios de citas siguen saliendo por WhatsApp.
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
            fieldId="correo-servidor"
            label="Servidor SMTP"
            hint="El host que entrega el proveedor del correo."
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_EMAIL_HOST_LENGTH"
            [value]="value().host"
            [error]="errors().host"
            (valueChange)="set('host', $event)"
          />
          <app-text-field
            fieldId="correo-puerto"
            label="Puerto SMTP"
            placeholder="587"
            inputMode="numeric"
            autocomplete="off"
            [required]="true"
            [value]="value().port"
            [error]="errors().port"
            (valueChange)="set('port', $event)"
          />
          <app-text-field
            fieldId="correo-usuario"
            label="Usuario SMTP"
            placeholder="clinica@miclinica.com"
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_EMAIL_USER_LENGTH"
            [value]="value().user"
            [error]="errors().user"
            (valueChange)="set('user', $event)"
          />
          <app-text-field
            fieldId="correo-contrasena"
            label="Contraseña de aplicación"
            type="password"
            autocomplete="new-password"
            [hint]="PASSWORD_NEVER_SHOWN_NOTICE"
            [required]="true"
            [value]="value().secret"
            [error]="errors().secret"
            (valueChange)="set('secret', $event)"
          />
          <app-text-field
            fieldId="correo-remitente"
            label="Remitente"
            placeholder="citas@miclinica.com"
            autocomplete="off"
            [required]="true"
            [maxLength]="MAX_EMAIL_SENDER_LENGTH"
            [value]="value().sender"
            [error]="errors().sender"
            (valueChange)="set('sender', $event)"
          />
          <app-text-field
            fieldId="correo-remitente-nombre"
            label="Nombre del remitente"
            placeholder="Centro Odontológico Villadent"
            autocomplete="off"
            [maxLength]="MAX_EMAIL_SENDER_NAME_LENGTH"
            [value]="value().senderName"
            [error]="errors().senderName"
            (valueChange)="set('senderName', $event)"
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
export class ClinicEmailForm {
  readonly clinicName = input.required<string>();
  readonly saving = input(false);
  readonly submitError = input<string | null>(null);
  readonly submitForm = output<ClinicEmailPayload>();
  /** The administrator no longer wants to edit these credentials. */
  readonly cancelForm = output<void>();

  protected readonly PASSWORD_NEVER_SHOWN_NOTICE = PASSWORD_NEVER_SHOWN_NOTICE;
  protected readonly MAX_EMAIL_HOST_LENGTH = MAX_EMAIL_HOST_LENGTH;
  protected readonly MAX_EMAIL_USER_LENGTH = MAX_EMAIL_USER_LENGTH;
  protected readonly MAX_EMAIL_SENDER_LENGTH = MAX_EMAIL_SENDER_LENGTH;
  protected readonly MAX_EMAIL_SENDER_NAME_LENGTH = MAX_EMAIL_SENDER_NAME_LENGTH;

  protected readonly value = signal<ClinicEmailFormValue>(emptyClinicEmailForm());
  protected readonly errors = signal<ClinicEmailErrors>({});

  protected set(field: keyof ClinicEmailFormValue, value: string): void {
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
    const errors = validateClinicEmail(this.value());
    this.errors.set(errors);
    if (Object.keys(errors).length > 0) {
      focusFirstInvalid(event.currentTarget as HTMLElement);
      return;
    }
    this.submitForm.emit(toClinicEmailPayload(this.value()));
  }
}
