import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { LucideCalendarCheck, LucideShieldCheck } from '@lucide/angular';
import {
  addDays,
  formatTimeFromMinutes,
  isWorkingDay,
  longDayName,
  shortDayName,
  toDateKey,
  workWeek,
} from '../../../core/domain';
import { ClinicConfig, ClinicConfigService } from '../../../core/clinic/clinic-config.service';
import { shiftsForDate, whatsappLink } from '../../../core/config/clinic';
import { Dentist } from '../../../core/models';
import { AppStore } from '../../../core/services/app-store.service';
import { BigButton } from '../../../shared/ui/big-button';
import { PublicFooter, PublicHeader } from '../../../shared/ui/public-header';
import { DentistDetailDialog } from '../components/dentist-detail-dialog';

interface HowItWorksStep {
  title: string;
  text: string;
}

interface AvailabilityDay {
  key: string;
  label: string;
  /** Opening windows of that day, already formatted: `8:00 AM - 12:00 PM`. */
  windows: string[];
}

const HOW_IT_WORKS: readonly HowItWorksStep[] = [
  {
    title: 'Elige tu horario',
    text: 'Escoge el odontólogo, el procedimiento y el día que más te convenga.',
  },
  { title: 'Déjanos tus datos', text: 'Solo necesitamos tu nombre y tu número de celular.' },
  {
    title: 'Recibe tu recordatorio',
    text: 'Te escribimos por WhatsApp antes de tu cita para que no la olvides.',
  },
];

/** How many working days the hero panel advertises. */
const PANEL_DAYS = 3;
/** Longest look-ahead when the nearest days have no free time. */
const PANEL_LOOKAHEAD_DAYS = 14;

/** Opening windows of a date as display text, in the same form as the footer. */
function openingWindows(clinic: ClinicConfig | null, dateKey: string): string[] {
  return shiftsForDate(clinic, dateKey).map(
    (shift) => `${formatTimeFromMinutes(shift.start)} - ${formatTimeFromMinutes(shift.end)}`,
  );
}

/** `Miércoles`: the long Spanish day name, capitalised like the footer's day labels. */
function dayLabel(date: Date): string {
  const name = longDayName(date);
  return name.charAt(0).toUpperCase() + name.slice(1);
}

@Component({
  selector: 'app-landing-page',
  imports: [
    NgTemplateOutlet,
    RouterLink,
    PublicHeader,
    PublicFooter,
    BigButton,
    LucideCalendarCheck,
    LucideShieldCheck,
    DentistDetailDialog,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-1 flex-col' },
  template: `
    <header appPublicHeader></header>
    <!-- The body already paints the canvas; each page shell re-asserts it so a card is a card here. -->
    <main class="canvas flex-1">
      <section class="public-container py-16 sm:py-20 lg:py-24">
        <div class="grid items-center gap-8 lg:grid-cols-5 lg:gap-12">
          <div class="flex flex-col items-start gap-6 lg:col-span-3">
            <!-- Taste's display step: the h1 clamp at the display weight, never bold. -->
            <h1
              class="reveal max-w-2xl text-5xl font-normal tracking-tight text-balance text-foreground"
            >
              Agenda tu cita en 2 minutos
            </h1>
            <p
              style="--reveal-delay: 70ms"
              class="reveal max-w-xl text-base leading-relaxed text-muted-foreground text-pretty sm:text-lg"
            >
              {{ heroPitch() }}
            </p>
            <div
              style="--reveal-delay: 140ms"
              class="reveal flex w-full flex-col gap-3 sm:flex-row"
            >
              <!-- Full width on a phone, content width from 640 up: a button never stretches. -->
              <a appBigButton size="lg" [full]="true" class="sm:w-auto" routerLink="/agendar"
                >Agendar mi cita</a
              >
            </div>
          </div>

          <aside
            style="--reveal-delay: 210ms"
            class="reveal card flex flex-col gap-6 lg:col-span-2"
            aria-labelledby="proximos-horarios"
          >
            <div class="flex items-center gap-2">
              <svg lucideCalendarCheck class="size-4 shrink-0 text-primary" aria-hidden="true"></svg>
              <h2 id="proximos-horarios" class="card-title">{{ panelTitle() }}</h2>
            </div>

            <ng-template #dayList let-days>
              <ul class="flex flex-col gap-4">
                @for (day of days; track day.key) {
                  <li class="flex flex-col gap-2">
                    <span class="text-xs font-medium text-muted-foreground">{{ day.label }}</span>
                    <div class="flex flex-wrap gap-2">
                      @for (window of day.windows; track window) {
                        <span
                          class="rounded-md border border-border bg-muted px-3 py-1 text-sm font-medium tabular-nums text-foreground"
                        >
                          {{ window }}
                        </span>
                      }
                    </div>
                  </li>
                }
              </ul>
            </ng-template>

            @if (availabilityStatus() === 'loading') {
              <p role="status" class="text-sm leading-relaxed text-muted-foreground">
                Buscando los próximos horarios…
              </p>
            } @else if (availability().length > 0) {
              <ng-container
                [ngTemplateOutlet]="dayList"
                [ngTemplateOutletContext]="{ $implicit: availability() }"
              />
              <a appBigButton variant="secondary" size="md" [full]="true" routerLink="/agendar">
                Ver todos los horarios
              </a>
            } @else if (showsOpeningHours()) {
              <!-- No bookable day, but the clinic does open: its hours are the honest card. -->
              <ng-container
                [ngTemplateOutlet]="dayList"
                [ngTemplateOutletContext]="{ $implicit: openingHours() }"
              />
              @if (whatsappUrl()) {
                <p class="text-base"><ng-container [ngTemplateOutlet]="whatsappLink" /></p>
              }
              <a appBigButton variant="secondary" size="md" [full]="true" routerLink="/agendar">
                Ver todos los horarios
              </a>
            } @else if (availabilityStatus() === 'error') {
              <p class="text-base leading-relaxed text-muted-foreground text-pretty">
                No pudimos cargar los horarios en este momento. Puedes agendar igual y elegir tu
                horario en el siguiente paso.
              </p>
              @if (whatsappUrl()) {
                <p class="text-base"><ng-container [ngTemplateOutlet]="whatsappLink" /></p>
              }
              <a appBigButton variant="secondary" size="md" [full]="true" routerLink="/agendar">
                Ver todos los horarios
              </a>
            } @else {
              <p class="text-base leading-relaxed text-muted-foreground text-pretty">
                No hay cupos en los próximos días.
                @if (whatsappUrl()) {
                  <ng-container [ngTemplateOutlet]="whatsappLink" /> y te ayudamos a encontrar un
                  horario.
                }
              </p>
            }
            <ng-template #whatsappLink>
              <a
                [href]="whatsappUrl()"
                target="_blank"
                rel="noopener"
                class="rounded-sm font-medium text-foreground underline decoration-1 underline-offset-4 outline-none transition-[text-decoration-thickness] hover:decoration-2 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-card"
                >Escríbenos por WhatsApp</a
              >
            </ng-template>
          </aside>
        </div>
      </section>

      <!-- The section heading is the page's second display step and sits on the ground;
           the three steps are one group, so they share a single card instead of three. -->
      <section class="public-container pb-16 sm:pb-20" aria-labelledby="como-funciona">
        <h2
          id="como-funciona"
          class="text-4xl font-normal tracking-tight text-balance text-foreground"
        >
          ¿Cómo funciona?
        </h2>
        <div class="card mt-8 lg:mt-12">
          <ol class="grid gap-6 sm:grid-cols-3" role="list">
            @for (step of howItWorks; track step.title) {
              <li class="flex flex-col gap-2">
                <h3 class="text-base font-medium text-foreground">{{ step.title }}</h3>
                <p class="text-base leading-relaxed text-muted-foreground text-pretty">
                  {{ step.text }}
                </p>
              </li>
            }
          </ol>
        </div>
      </section>

      @if (dentists().length > 0) {
        <section class="public-container pb-16 sm:pb-20 lg:pb-24" aria-labelledby="equipo">
          <div class="flex flex-col gap-2">
            <h2 id="equipo" class="text-4xl font-normal tracking-tight text-balance text-foreground">
              Nuestro equipo
            </h2>
            <p class="text-lg text-muted-foreground text-pretty">
              Cada odontólogo tiene su propia agenda.
            </p>
          </div>
          <div class="card mt-8 lg:mt-12">
            <ul class="grid grid-cols-[repeat(auto-fit,minmax(min(100%,16rem),1fr))] gap-4">
              @for (d of dentists(); track d.id) {
                <li>
                  <!-- The whole card is the control: one tab stop per dentist, native Enter/Space. -->
                  <button
                    #profileTrigger
                    type="button"
                    class="flex w-full items-center gap-3 rounded-md p-1 text-left outline-none transition-colors hover:bg-secondary/50 focus-visible:bg-secondary/50 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-card"
                    [attr.aria-haspopup]="'dialog'"
                    (click)="openDentist(d, profileTrigger)"
                  >
                    @if (d.photoUrl) {
                      <img
                        [src]="d.photoUrl"
                        alt=""
                        class="size-12 shrink-0 rounded-full object-cover"
                      />
                    } @else {
                      <!-- The ink plate, not the 6% accent tint: a tint of the card is invisible on the card. -->
                      <span
                        class="flex size-12 shrink-0 items-center justify-center rounded-full bg-primary text-sm font-semibold text-primary-foreground"
                        aria-hidden="true"
                      >
                        {{ d.initials }}
                      </span>
                    }
                    <span class="flex min-w-0 flex-col">
                      <span class="text-base font-medium leading-tight text-foreground">{{ d.name }}</span>
                      <span class="text-sm text-muted-foreground">{{ d.specialty }}</span>
                      @if (d.description !== d.specialty) {
                        <span class="text-sm text-muted-foreground text-pretty">{{ d.description }}</span>
                      }
                    </span>
                  </button>
                </li>
              }
            </ul>
            <div class="card-divider mt-6 flex items-center gap-2 text-xs text-muted-foreground">
              <svg lucideShieldCheck class="size-4 shrink-0 text-primary" aria-hidden="true"></svg>
              <span>Tus datos solo se usan para gestionar tu cita.</span>
            </div>
          </div>
        </section>

        @if (selectedDentist(); as dentist) {
          <app-dentist-detail-dialog [dentist]="dentist" (closed)="closeDentist()" />
        }
      }
    </main>
    <footer appPublicFooter></footer>
  `,
})
export class LandingPage implements OnInit {
  private readonly store = inject(AppStore);
  private readonly clinicConfig = inject(ClinicConfigService);

  protected readonly howItWorks = HOW_IT_WORKS;
  protected readonly dentists = this.store.dentists;
  protected readonly whatsappUrl = computed(() => {
    const whatsapp = this.clinicConfig.clinic()?.whatsapp;
    return whatsapp ? whatsappLink(whatsapp) : '';
  });
  /**
   * Subtext of the hero. It names the clinic that answered this host, and stays neutral on a
   * host with no clinic (S7): no clinic's name is baked into the page (L10).
   */
  protected readonly heroPitch = computed(() => {
    const shortName = this.clinicConfig.clinic()?.shortName;
    const opening = shortName ? `escoge tu horario en ${shortName}` : 'escoge tu horario';
    return `Sin llamadas ni esperas: ${opening}, déjanos tu celular y te recordamos por WhatsApp.`;
  });
  protected readonly availability = signal<AvailabilityDay[]>([]);
  protected readonly availabilityStatus = signal<'loading' | 'loaded' | 'error'>('loading');
  /**
   * Opening hours of the loaded clinic, one row per open day of the current week, read
   * from the schedule it delivered (S2). Display only: which slots exist is still the
   * API's call (S3). Empty while the clinic has not loaded or opens no day at all.
   */
  protected readonly openingHours = computed<AvailabilityDay[]>(() => {
    const clinic = this.clinicConfig.clinic();
    return workWeek(this.store.now())
      .map((date): AvailabilityDay => {
        const key = toDateKey(date);
        return { key, label: dayLabel(date), windows: openingWindows(clinic, key) };
      })
      .filter((day) => day.windows.length > 0);
  });
  /**
   * The card advertises the opening hours instead of free slots: the API had no bookable
   * day and the clinic does have a schedule (a just-created clinic has no dentists yet).
   */
  protected readonly showsOpeningHours = computed(
    () =>
      this.availabilityStatus() === 'loaded' &&
      this.availability().length === 0 &&
      this.openingHours().length > 0,
  );
  /** Heading of the card, honest about what it lists: hours or slots. */
  protected readonly panelTitle = computed(() =>
    this.showsOpeningHours() ? 'Horarios de atención' : 'Próximos horarios',
  );
  protected readonly selectedDentist = signal<Dentist | null>(null);
  private dentistTrigger: HTMLButtonElement | null = null;

  protected openDentist(dentist: Dentist, trigger: HTMLButtonElement): void {
    this.dentistTrigger = trigger;
    this.selectedDentist.set(dentist);
  }

  protected closeDentist(): void {
    const trigger = this.dentistTrigger;
    this.dentistTrigger = null;
    this.selectedDentist.set(null);
    // Return focus after the dialog leaves the DOM, so the card receives it.
    if (trigger) setTimeout(() => trigger.focus(), 0);
  }

  ngOnInit(): void {
    void this.loadAvailability();
  }

  /**
   * Next working days with free time from the API, so the hero never "invents"
   * availability; each day then advertises its real opening windows instead of
   * a handful of single slots.
   */
  private async loadAvailability(): Promise<void> {
    try {
      await this.store.ensureCatalogs();
      const dentists = this.store.dentists();
      const procedure = this.store.procedures()[0];
      if (dentists.length === 0 || !procedure) {
        this.availabilityStatus.set('loaded');
        return;
      }
      const start = this.store.now();
      const today = toDateKey(start);
      const days: AvailabilityDay[] = [];
      let receivedResponse = false;
      let askedTheApi = false;
      for (let offset = 0; offset < PANEL_LOOKAHEAD_DAYS && days.length < PANEL_DAYS; offset++) {
        const date = addDays(start, offset);
        const key = toDateKey(date);
        if (!isWorkingDay(this.clinicConfig.clinic(), key)) continue;
        askedTheApi = true;
        const responses = await Promise.allSettled(
          dentists.map((dentist) => this.store.availability(dentist.id, procedure.id, key)),
        );
        const successful = responses.filter((response) => response.status === 'fulfilled');
        receivedResponse ||= successful.length > 0;
        const hasFreeTime = successful.some((response) => response.value.length > 0);
        if (!hasFreeTime) continue;
        days.push({
          key,
          label: key === today ? 'Hoy' : shortDayName(date),
          windows: openingWindows(this.clinicConfig.clinic(), key),
        });
      }
      this.availability.set(days);
      // Only a call that was made and failed is an error: a clinic that opens no day of
      // the lookahead is loaded with no free time, not broken.
      this.availabilityStatus.set(receivedResponse || !askedTheApi ? 'loaded' : 'error');
    } catch {
      this.availabilityStatus.set('error');
    }
  }
}
