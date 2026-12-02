import { ChangeDetectionStrategy, Component, DestroyRef, inject, input, OnInit, signal } from '@angular/core';
import { toApiError } from '../../../core/api/api-error';
import { ClinicApi } from '../../../core/api/clinic-api';
import { PlatformStaffDto } from '../../../core/api/api.types';
import { AlertMessage } from '../../../shared/ui/alert-message';

@Component({
  selector: 'app-clinic-staff-section',
  imports: [AlertMessage],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-col gap-3 border-t border-border pt-4' },
  template: `
    <h3 class="card-title">Personal de la clínica</h3>
    @if (error(); as message) { <p appAlertMessage>{{ message }}</p> }
    @if (loading()) {
      <p role="status">Cargando personal…</p>
    } @else if (members(); as roster) {
      @if (roster.length === 0) {
        <p class="text-sm text-muted-foreground">Esta clínica no tiene personal registrado.</p>
      } @else {
        <ul class="divide-y divide-border">
          @for (member of roster; track member.id) {
            <li class="flex flex-wrap items-center justify-between gap-2 py-3">
              <div class="min-w-0 break-words">
                <p class="font-medium">{{ member.name }}</p>
                <p class="text-sm text-muted-foreground">{{ member.email }} ·
                  {{ member.role === 'AUXILIAR' ? 'Auxiliar' : 'Odontólogo' }} ·
                  {{ member.active ? 'Cuenta activa' : 'Cuenta inactiva' }}
                </p>
              </div>
              <button type="button" class="btn-quiet min-h-11" [disabled]="busy() || !!temporary() || !!confirming()"
                [attr.aria-label]="'Restablecer contraseña de ' + member.name"
                (click)="confirming.set(member)">
                Restablecer contraseña
              </button>
            </li>
          }
        </ul>
      }
    } @else {
      <button type="button" class="btn-quiet min-h-11 self-start" (click)="load()">Reintentar</button>
    }

    @if (confirming(); as member) {
      <div class="rounded-md border border-border p-4">
        <p>Se sustituirá la contraseña de {{ member.name }} por una temporal.</p>
        <div class="mt-2 flex flex-wrap gap-2">
          <button type="button" class="btn-quiet min-h-11" [disabled]="busy()" (click)="reset(member)">
            Confirmar restablecimiento
          </button>
          <button type="button" class="btn-quiet min-h-11" [disabled]="busy()" (click)="confirming.set(null)">
            Cancelar
          </button>
        </div>
      </div>
    }

    @if (temporary(); as result) {
      <div class="rounded-md border border-border p-4">
        <p class="font-medium">Contraseña temporal para {{ result.name }}</p>
        <p class="break-all"><code>{{ result.password }}</code></p>
        <p class="text-sm text-muted-foreground">
          No se volverá a mostrar. La persona deberá cambiarla cuando inicie sesión.
        </p>
        <div class="mt-2 flex flex-wrap gap-2">
          <button type="button" class="btn-quiet min-h-11" (click)="copy(result.password)">Copiar contraseña</button>
          <button type="button" class="btn-quiet min-h-11" (click)="dismiss()">Cerrar</button>
        </div>
        @if (copied()) { <p role="status">Contraseña copiada.</p> }
      </div>
    }
  `,
})
export class ClinicStaffSection implements OnInit {
  private readonly api = inject(ClinicApi);
  private readonly destroy = inject(DestroyRef);
  readonly clinicId = input.required<number>();
  protected readonly members = signal<PlatformStaffDto[] | null>(null);
  protected readonly confirming = signal<PlatformStaffDto | null>(null);
  protected readonly temporary = signal<{ name: string; password: string } | null>(null);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly copied = signal(false);

  ngOnInit(): void {
    void this.load();
  }

  protected async load(): Promise<void> {
    this.loading.set(true);
    this.error.set(null);
    try {
      this.members.set(await this.api.platformStaff(this.clinicId()));
    } catch (error) {
      this.error.set(toApiError(error).message);
    } finally {
      this.loading.set(false);
    }
  }

  protected async reset(member: PlatformStaffDto): Promise<void> {
    if (this.busy() || this.temporary()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      const result = await this.api.resetStaffPassword(this.clinicId(), member.id);
      if (this.destroy.destroyed) return;
      this.temporary.set({ name: member.name, password: result.temporaryPassword });
      this.confirming.set(null);
    } catch (error) {
      this.error.set(toApiError(error).message);
    } finally {
      this.busy.set(false);
    }
  }

  protected async copy(password: string): Promise<void> {
    this.error.set(null);
    try {
      await navigator.clipboard.writeText(password);
      if (this.temporary()?.password === password) this.copied.set(true);
    } catch {
      this.error.set('No pudimos copiar la contraseña. Puedes seleccionarla y copiarla manualmente.');
    }
  }

  protected dismiss(): void {
    this.temporary.set(null);
    this.copied.set(false);
    this.error.set(null);
  }
}
