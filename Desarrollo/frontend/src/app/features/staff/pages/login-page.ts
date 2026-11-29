import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import {
  SESSION_CLOSED_BY_CLINIC,
  SESSION_CLOSED_PARAM,
} from '../../../core/services/app-store.service';
import { PublicFooter, PublicHeader } from '../../../shared/ui/public-header';
import { LoginForm } from '../components/login-form';

/** Copy of a session the backend closed because of the clinic (S10); it names no clinic. */
export const SESSION_CLOSED_MESSAGE = 'Cerramos tu sesión porque pertenece a otra clínica.';

@Component({
  selector: 'app-login-page',
  imports: [PublicHeader, PublicFooter, LoginForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-1 flex-col' },
  template: `
    <header appPublicHeader></header>
    <main class="flex flex-1 items-center">
      <div class="mx-auto w-full max-w-5xl px-4 py-16 sm:px-6 lg:px-8">
        <div class="mx-auto flex w-full max-w-md flex-col gap-4">
          @if (notice; as message) {
            <p role="status" class="rounded-md border border-border bg-secondary px-4 py-3 text-sm text-muted-foreground">
              {{ message }}
            </p>
          }
          <app-login-form />
        </div>
      </div>
    </main>
    <footer appPublicFooter></footer>
  `,
})
export class LoginPage {
  private readonly route = inject(ActivatedRoute);

  /**
   * Drop of a session the backend rejected because of the clinic (S10). The store
   * lands here with the reason in the URL, so a reload shows the same sentence.
   */
  protected readonly notice: string | null =
    this.route.snapshot.queryParamMap.get(SESSION_CLOSED_PARAM) === SESSION_CLOSED_BY_CLINIC
      ? SESSION_CLOSED_MESSAGE
      : null;
}
