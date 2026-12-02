import { ChangePasswordForm } from '../components/change-password-form';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { AppStore } from '../../../core/services/app-store.service';
import { AssistantProfilePage } from './assistant-profile-page';
import { DentistProfilePage } from './dentist-profile-page';

/**
 * «Mi perfil» owner. The route is the same for both clinic roles, but each one edits a
 * different profile: the dentist the card patients see in the public booking flow, the
 * assistant what «Nuestro equipo» publishes about her on the home page.
 */
@Component({
  selector: 'app-staff-profile-page',
  imports: [DentistProfilePage, AssistantProfilePage, ChangePasswordForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (isDentist()) {
      <app-dentist-profile-page />
    } @else {
      <app-assistant-profile-page />
    }
    <section class="card mt-6 flex flex-col gap-4" aria-labelledby="change-password-title">
      <h2 id="change-password-title" class="card-title">Cambiar contraseña</h2>
      <app-change-password-form class="block max-w-md" />
    </section>
  `,
})
export class StaffProfilePage {
  private readonly store = inject(AppStore);

  protected readonly isDentist = computed(() => this.store.session()?.role === 'Odontóloga');
}
