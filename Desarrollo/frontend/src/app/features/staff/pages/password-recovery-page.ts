import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { toApiError } from '../../../core/api/api-error';
import { ClinicApi } from '../../../core/api/clinic-api';
import { AlertMessage } from '../../../shared/ui/alert-message';
import { BigButton } from '../../../shared/ui/big-button';
import { TextField } from '../../../shared/ui/field';
import { PublicHeader } from '../../../shared/ui/public-header';
import { newPasswordError, PasswordFields } from '../components/password-fields';

const MISSING_TOKEN = 'El enlace para restablecer la contraseña venció o ya se usó. Solicita uno nuevo.';

@Component({
  selector: 'app-password-recovery-page',
  imports: [PublicHeader, RouterLink, AlertMessage, BigButton, TextField, PasswordFields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-1 flex-col' },
  template: `
    <header appPublicHeader></header>
    <main class="mx-auto w-full max-w-md px-4 py-12 sm:py-16">
      <section class="card flex flex-col gap-5">
        <h1 class="page-title">{{ reset ? 'Restablecer contraseña' : 'Recuperar contraseña' }}</h1>
        @if (notice(); as message) {
          <p role="status">{{ message }}</p>
        } @else {
          @if (error(); as message) { <p appAlertMessage>{{ message }}</p> }
          @if (!reset || token) {
            <form class="flex flex-col gap-4" [attr.aria-busy]="pending()" (submit)="submit($event)">
              @if (reset) {
                <app-password-fields [(password)]="password" [(confirmation)]="confirmation" />
              } @else {
                <p class="text-sm text-muted-foreground">Escribe el correo que usas para ingresar a la clínica.</p>
                <app-text-field fieldId="recovery-email" label="Correo electrónico" type="email"
                  autocomplete="email" [required]="true" [(value)]="email" />
              }
              <button appBigButton type="submit" [disabled]="pending()">
                {{ reset ? 'Guardar contraseña' : 'Enviar enlace' }}
              </button>
            </form>
          } @else {
            <a routerLink="/olvide-mi-contrasena" class="btn-quiet min-h-11">Solicitar otro enlace</a>
          }
        }
        <a routerLink="/ingreso" class="btn-quiet min-h-11">Volver al ingreso</a>
      </section>
    </main>
  `,
})
export class PasswordRecoveryPage {
  private readonly route = inject(ActivatedRoute).snapshot;
  private readonly api = inject(ClinicApi);
  protected readonly reset = this.route.data['mode'] === 'reset';
  protected readonly token = this.route.queryParamMap.get('token');
  protected readonly error = signal<string | null>(this.reset && !this.token ? MISSING_TOKEN : null);
  protected readonly notice = signal<string | null>(null);
  protected readonly pending = signal(false);
  protected readonly email = signal('');
  protected readonly password = signal('');
  protected readonly confirmation = signal('');

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.pending() || this.notice() || (this.reset && !this.token)) return;
    this.error.set(this.reset ? newPasswordError(this.password(), this.confirmation()) : null);
    if (this.error()) return;
    this.pending.set(true);
    try {
      if (this.reset && this.token) {
        await this.api.resetPassword(this.token, this.password());
        this.password.set('');
        this.confirmation.set('');
        this.notice.set('Actualizamos tu contraseña.');
      } else {
        const response = await this.api.forgotPassword(this.email().trim());
        this.notice.set(response.message);
      }
    } catch (error) {
      this.error.set(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }
}
