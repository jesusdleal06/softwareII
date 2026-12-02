import { inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';

export const PASSWORD_CHANGE_REQUIRED = 'PASSWORD_CHANGE_REQUIRED';
export const FORCED_PASSWORD_CHANGE_PATH = 'cambiar-contrasena-temporal';

@Injectable({ providedIn: 'root' })
export class PasswordChangeGate {
  private readonly router = inject(Router);
  private readonly state = signal(false);
  private revision = 0;
  readonly required = this.state.asReadonly();

  get version(): number {
    return this.revision;
  }

  require(): void {
    if (this.state()) return;
    this.state.set(true);
    // Sign-in may still be preparing the session. The gate guards its next navigation.
    const current = this.router.url.split(/[?#]/, 1)[0];
    const target = `/${FORCED_PASSWORD_CHANGE_PATH}`;
    if (current !== '/ingreso' && current !== target) {
      void this.router.navigateByUrl(target, { replaceUrl: true });
    }
  }

  clear(): void {
    // In-flight failures from the old credentials cannot re-lock the current session.
    this.revision++;
    this.state.set(false);
  }
}
