import { ChangeDetectionStrategy, Component, model } from '@angular/core';
import { TextField } from '../../../shared/ui/field';

export function newPasswordError(password: string, confirmation: string): string | null {
  if (!password.trim() || password.length < 8) return 'La contraseña debe tener al menos 8 caracteres.';
  if (password !== confirmation) return 'Las contraseñas no coinciden.';
  return null;
}

@Component({
  selector: 'app-password-fields',
  imports: [TextField],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-col gap-4' },
  template: `
    <app-text-field
      fieldId="new-password" type="password" label="Contraseña nueva"
      autocomplete="new-password" [required]="true" [(value)]="password" />
    <app-text-field
      fieldId="confirm-password" type="password" label="Confirmar contraseña"
      autocomplete="new-password" [required]="true" [(value)]="confirmation" />
  `,
})
export class PasswordFields {
  readonly password = model.required<string>();
  readonly confirmation = model.required<string>();
}
