import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../api/api-error';
import { Clinic } from '../models';
import { clinicSlugFromHostname } from './clinic-slug';

/** State of the clinic configuration every screen depends on. */
export type ClinicStatus = 'loading' | 'ready' | 'notFound' | 'error';

/** Exact message of the not-found page (S1: «Clínica no encontrada.»). */
export const CLINIC_NOT_FOUND_MESSAGE = 'Clínica no encontrada.';

/** One opening window; `start`/`end` are `HH:mm` strings, `end` exclusive. */
export interface ClinicShift {
  name: string;
  start: string;
  end: string;
}

/** Opening windows of one weekday, `dayOfWeek` 1 = Monday … 7 = Sunday. */
export interface ClinicScheduleDay {
  dayOfWeek: number;
  shifts: ClinicShift[];
}

/** Logo and colour of the clinic; either logo is absent when it is not set. */
export interface ClinicBranding {
  logoUrl: string | null;
  logoDarkUrl: string | null;
  primaryColor: string;
  siteDescription: string;
}

/** `GET /api/v1/public/clinic`: the `Clinic` contact data plus schedule, branding and policy. */
export interface ClinicConfig extends Clinic {
  slug: string;
  timeZone: string;
  countryCode: string;
  schedule: ClinicScheduleDay[];
  branding: ClinicBranding;
  privacyPolicy: string;
}

/**
 * Clinic configuration of the current host (S1). The app initializer awaits
 * `load()` before the first screen renders; the whole site then reads `clinic()`.
 * The schedule is for display only: which slots exist is still decided by the API (S3).
 */
@Injectable({ providedIn: 'root' })
export class ClinicConfigService {
  private readonly http = inject(HttpClient);
  private readonly document = inject(DOCUMENT);
  private readonly state = signal<ClinicStatus>('loading');
  private readonly config = signal<ClinicConfig | null>(null);
  private pending: Promise<ClinicConfig | null> | null = null;

  readonly status = this.state.asReadonly();
  readonly clinic = this.config.asReadonly();
  /** Clinic requested by `location.hostname`; `null` on a bare host or an IP. */
  readonly slug = computed(() => clinicSlugFromHostname(this.document.location?.hostname ?? ''));

  /**
   * Loads the clinic once and shares the result with every caller.
   * The promise never rejects: 404 means «Clínica no encontrada.» and any other
   * failure leaves the rest of the site usable instead of blocking startup.
   */
  load(): Promise<ClinicConfig | null> {
    this.pending ??= this.fetch();
    return this.pending;
  }

  private async fetch(): Promise<ClinicConfig | null> {
    try {
      const config = await firstValueFrom(this.http.get<ClinicConfig>('/api/v1/public/clinic'));
      this.config.set(config);
      this.state.set('ready');
      return config;
    } catch (error) {
      this.state.set(toApiError(error).status === 404 ? 'notFound' : 'error');
      return null;
    }
  }
}
