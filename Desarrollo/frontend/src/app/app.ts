import { DOCUMENT } from '@angular/common';
import { Component, effect, inject } from '@angular/core';
import { Meta, Title } from '@angular/platform-browser';
import { RouterOutlet } from '@angular/router';
import {
  applyClinicPrimaryColor,
  clinicTitle,
  NEUTRAL_DESCRIPTION,
  NEUTRAL_TITLE,
} from './core/clinic/clinic-branding';
import { ClinicConfigService } from './core/clinic/clinic-config.service';

/**
 * Root shell. Besides the outlet it carries the brand of the clinic this host serves
 * (S7): the primary colour on `:root`, and the title and description from the loaded
 * configuration. `index.html` keeps the neutral «AgendaPro», so a crawler that does not
 * run JS sees the product and never another clinic's name.
 */
@Component({
  imports: [RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
  // Pages are flex columns that fill the body (`min-h-dvh flex flex-col` in index.html).
  host: { class: 'flex flex-1 flex-col' },
})
export class App {
  private readonly document = inject(DOCUMENT);
  private readonly title = inject(Title);
  private readonly meta = inject(Meta);
  private readonly clinic = inject(ClinicConfigService).clinic;

  constructor() {
    effect(() => {
      const clinic = this.clinic();
      // A colour the clinic did not send, or one that misses AA against white, removes
      // the property again: the palette of `styles.css` paints the primary then.
      applyClinicPrimaryColor(
        this.document.documentElement,
        clinic?.branding.primaryColor ?? null,
      );
      this.title.setTitle(clinic ? clinicTitle(clinic.name) : NEUTRAL_TITLE);
      this.meta.updateTag({
        name: 'description',
        content: clinic?.branding.siteDescription ?? NEUTRAL_DESCRIPTION,
      });
    });
  }
}
