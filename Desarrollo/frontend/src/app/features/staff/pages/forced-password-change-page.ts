import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { landingPathFor } from '../../../core/guards/staff-access';
import { AppStore } from '../../../core/services/app-store.service';
import { ChangePasswordForm } from '../components/change-password-form';

@Component({
  selector: 'app-forced-password-change-page',
  imports: [ChangePasswordForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="mx-auto w-full max-w-md px-4 py-12 sm:py-16">
      <section class="card flex flex-col gap-5">
        <h1 class="page-title">Cambiar contraseña temporal</h1>
        <p class="text-sm text-muted-foreground">Debes cambiar tu contraseña temporal.</p>
        <app-change-password-form (changed)="finish()" />
      </section>
    </main>
  `,
})
export class ForcedPasswordChangePage {
  private readonly store = inject(AppStore);
  private readonly router = inject(Router);

  protected async finish(): Promise<void> {
    await this.store.restoreDentistAfterPasswordChange().catch(() => undefined);
    await this.router.navigateByUrl(landingPathFor(this.store.session()), { replaceUrl: true });
  }
}
