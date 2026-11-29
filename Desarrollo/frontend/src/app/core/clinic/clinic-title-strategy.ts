import { effect, inject, Injectable } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';
import { pageTitle } from './clinic-branding';
import { ClinicConfigService } from './clinic-config.service';

/**
 * Names the tab (S7). The router calls `updateTitle` at the end of every navigation, so this
 * is the only writer of `document.title`: a shell that wrote it once had the static route
 * title put back on top of the clinic name on the next navigation, and every host ended up
 * reading «AgendaPro».
 *
 * The title is the route the visitor is on plus the clinic of the host, or the neutral
 * product on a host that names no clinic — never a clinic name baked into a route.
 *
 * Contract: `clinic-title-strategy.spec.ts`.
 */
@Injectable({ providedIn: 'root' })
export class ClinicTitleStrategy extends TitleStrategy {
  private readonly title = inject(Title);
  private readonly clinic = inject(ClinicConfigService).clinic;
  /** Route the visitor is on; `null` before the first navigation. */
  private snapshot: RouterStateSnapshot | null = null;

  constructor() {
    super();
    // The app initializer normally loads the clinic before the first navigation, but a
    // configuration that arrives later still names the tab without losing the route.
    effect(() => {
      this.clinic();
      if (this.snapshot) this.write(this.snapshot);
    });
  }

  override updateTitle(snapshot: RouterStateSnapshot): void {
    this.snapshot = snapshot;
    this.write(snapshot);
  }

  private write(snapshot: RouterStateSnapshot): void {
    this.title.setTitle(pageTitle(this.buildTitle(snapshot), this.clinic()?.name ?? null));
  }
}
