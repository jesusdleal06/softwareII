import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { LucideCalendarCheck, LucideShieldCheck } from '@lucide/angular';
import {
  addDays,
  formatTimeFromMinutes,
  isWorkingDay,
  shortDayName,
  toDateKey,
} from '../../../core/domain';
import { ClinicConfig, ClinicConfigService } from '../../../core/clinic/clinic-config.service';
import { shiftsForDate, whatsappLink } from '../../../core/config/clinic';
import { Assistant, Dentist } from '../../../core/models';
import { AppStore } from '../../../core/services/app-store.service';
import { BigButton } from '../../../shared/ui/big-button';
import { PublicFooter, PublicHeader } from '../../../shared/ui/public-header';
import { AssistantDetailDialog } from '../components/assistant-detail-dialog';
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
    title: 'Te confirmamos y te recordamos',
    text: 'Te escribimos por WhatsApp al agendar y antes de tu cita para que no la olvides.',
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

/** The label the panel prints for a day: `Hoy` for today, else its short name (`Mié`). */
function dayLabel(date: Date, todayKey: string): string {
  return toDateKey(date) === todayKey ? 'Hoy' : shortDayName(date);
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
    AssistantDetailDialog,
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
              <h2 id="proximos-horarios" class="card-title">Próximos horarios</h2>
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
            } @else if (panelDays().length > 0) {
              <!-- One card for both states: free slots from the API, or the clinic's own
                   schedule when it has no bookable day yet. -->
              <ng-container
                [ngTemplateOutlet]="dayList"
                [ngTemplateOutletContext]="{ $implicit: panelDays() }"
              />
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

      @if (dentists().length > 0 || assistants().length > 0) {
        <section class="public-container pb-16 sm:pb-20 lg:pb-24" aria-labelledby="equipo">
          <div class="flex flex-col gap-2">
            <h2 id="equipo" class="text-4xl font-normal tracking-tight text-balance text-foreground">
              Nuestro equipo
            </h2>
            <p class="text-lg text-muted-foreground text-pretty">
              Las personas que te atienden en la clínica.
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
              @for (a of assistants(); track a.id) {
                <li>
                  <!-- S5: her card opens her own sheet, with the same reach as a dentist card. -->
                  <button
                    #assistantTrigger
                    type="button"
                    class="flex w-full items-center gap-3 rounded-md p-1 text-left outline-none transition-colors hover:bg-secondary/50 focus-visible:bg-secondary/50 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-card"
                    [attr.aria-haspopup]="'dialog'"
                    (click)="openAssistant(a, assistantTrigger)"
                  >
                    @if (a.photoUrl) {
                      <img
                        [src]="a.photoUrl"
                        alt=""
                        class="size-12 shrink-0 rounded-full object-cover"
                      />
                    } @else {
                      <span
                        class="flex size-12 shrink-0 items-center justify-center rounded-full bg-primary text-sm font-semibold text-primary-foreground"
                        aria-hidden="true"
                      >
                        {{ a.initials }}
                      </span>
                    }
                    <span class="flex min-w-0 flex-col">
                      <span class="text-base font-medium leading-tight text-foreground">{{ a.name }}</span>
                      <span class="text-sm text-muted-foreground">{{ a.position }}</span>
                      @if (a.description && a.description !== a.position) {
                        <span class="text-sm text-muted-foreground text-pretty">{{ a.description }}</span>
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
        @if (selectedAssistant(); as assistant) {
          <app-assistant-detail-dialog [assistant]="assistant" (closed)="closeAssistant()" />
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
  protected readonly assistants = this.store.assistants;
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
   * Days of the clinic's own schedule: the next open days from today, inside the same
   * look-ahead and with the same labels the slot branch uses, read from the schedule the
   * configuration delivered (S2). Display only: which slots exist is still the API's call
   * (S3). Empty while the clinic has not loaded or opens no day in the horizon.
   */
  private readonly scheduleDays = computed<AvailabilityDay[]>(() => {
    const clinic = this.clinicConfig.clinic();
    const now = this.store.now();
    const today = toDateKey(now);
    const days: AvailabilityDay[] = [];
    for (let offset = 0; offset < PANEL_LOOKAHEAD_DAYS && days.length < PANEL_DAYS; offset++) {
      const date = addDays(now, offset);
      const key = toDateKey(date);
      if (!isWorkingDay(clinic, key)) continue;
      days.push({ key, label: dayLabel(date, today), windows: openingWindows(clinic, key) });
    }
    return days;
  });
  /**
   * What the card lists, in one shape for both states: the free slots the API found, or —
   * when it found none but the clinic does open — the windows of its next open days.
   */
  protected readonly panelDays = computed<AvailabilityDay[]>(() =>
    this.availabilityStatus() === 'loaded' && this.availability().length === 0
      ? this.scheduleDays()
      : this.availability(),
  );
  protected readonly selectedDentist = signal<Dentist | null>(null);
  private dentistTrigger: HTMLButtonElement | null = null;

  protected readonly selectedAssistant = signal<Assistant | null>(null);
  private assistantTrigger: HTMLButtonElement | null = null;

  protected openAssistant(assistant: Assistant, trigger: HTMLButtonElement): void {
    this.assistantTrigger = trigger;
    this.selectedAssistant.set(assistant);
  }

  protected closeAssistant(): void {
    const trigger = this.assistantTrigger;
    this.assistantTrigger = null;
    this.selectedAssistant.set(null);
    // Return focus after the dialog leaves the DOM, so the card receives it.
    if (trigger) setTimeout(() => trigger.focus(), 0);
  }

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
          label: dayLabel(date, today),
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
