import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { toApiError } from '../../../core/api/api-error';
import { ClinicApi } from '../../../core/api/clinic-api';
import { AlertMessage } from '../../../shared/ui/alert-message';
import { BigButton } from '../../../shared/ui/big-button';
import { TextField } from '../../../shared/ui/field';
import { newPasswordError, PasswordFields } from './password-fields';

@Component({
  selector: 'app-change-password-form',
  imports: [AlertMessage, BigButton, TextField, PasswordFields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="flex flex-col gap-4" [attr.aria-busy]="pending()" (submit)="submit($event)">
      @if (error(); as message) { <p appAlertMessage>{{ message }}</p> }
      @if (saved()) { <p role="status">Actualizamos tu contraseña.</p> }
      <app-text-field fieldId="current-password" label="Contraseña actual" type="password"
        autocomplete="current-password" [required]="true" [(value)]="current" />
      <app-password-fields [(password)]="password" [(confirmation)]="confirmation" />
      <button appBigButton type="submit" [disabled]="pending()">Guardar contraseña</button>
    </form>
  `,
})
export class ChangePasswordForm {
  private readonly api = inject(ClinicApi);
  readonly changed = output<void>();
  protected readonly current = signal('');
  protected readonly password = signal('');
  protected readonly confirmation = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly pending = signal(false);
  protected readonly saved = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.pending()) return;
    this.saved.set(false);
    this.error.set(newPasswordError(this.password(), this.confirmation()));
    if (this.error()) return;
    this.pending.set(true);
    try {
      await this.api.changePassword(this.current(), this.password());
      this.current.set('');
      this.password.set('');
      this.confirmation.set('');
      this.saved.set(true);
      this.changed.emit();
    } catch (error) {
      this.error.set(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }
}
