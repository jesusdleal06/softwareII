import { ChangeDetectionStrategy, Component, computed, inject, input, linkedSignal, output } from '@angular/core';
import { LucideCalendarX } from '@lucide/angular';
import { ClinicConfigService } from '../../../core/clinic/clinic-config.service';
import { shiftsForDate } from '../../../core/config/clinic';
import { STATUS_STYLES } from '../../../core/data/status-styles';
import {
  endOf,
  formatPhone,
  formatTime,
  formatTimeFromMinutes,
  toDateKey,
  toMinutes,
} from '../../../core/domain';
import { Appointment, Dentist } from '../../../core/models';
import { closedDayWord } from '../../../shared/booking/slot-picker';
import { mediaQuery } from '../../../shared/browser/media-query';
import { cn } from '../../../shared/ui/class-names';

const DAY_START_FALLBACK = 8 * 60; // 8:00
const DAY_END_FALLBACK = 18 * 60; // 18:00
/** 30 min = 72px: enough for name + procedure without clipping. */
const PX_PER_MINUTE = 2.4;
/** Room so the first and last hour labels are not clipped. */
const MARGIN = 16;
const TIME_AXIS_REM = 5;
const SINGLE_LANE_MAX_REM = 30;
export const SINGLETON_FRAME_CONTENT_WIDTH = `${TIME_AXIS_REM + SINGLE_LANE_MAX_REM}rem`;
/** The cap of the frame, borders included, so the box never outgrows its column. */
export const SINGLETON_FRAME_MAX_WIDTH = `calc(${SINGLETON_FRAME_CONTENT_WIDTH} + 2px)`;

/**
 * The block keeps its proportional height, but spends 6px on each side on an invisible
 * pseudo-element so even a 15-minute slot (32px) reaches the 44px touch target without
 * overlapping its neighbours visually. Elevation is the status hairline alone: one rule
 * on all four sides, never a coloured side bar, and the status fill stays the map's (S5).
 * Hover and press move the fill a step toward the ink; nothing moves the box, so the
 * neighbouring blocks never shift.
 */
const BLOCK_BASE =
  "absolute inset-x-1.5 rounded-md border text-left leading-tight outline-none transition-colors hover:brightness-95 active:brightness-90 after:absolute after:inset-x-0 after:-top-1.5 after:-bottom-1.5 after:content-[''] focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-card";
const BLOCK_CONTENT = 'absolute inset-0 flex flex-col gap-0.5 overflow-hidden px-2 sm:px-2.5';

function positionFor(minutes: number, axisStart: number): number {
  return (minutes - axisStart) * PX_PER_MINUTE + MARGIN;
}

interface Block {
  appointment: Appointment;
  label: string;
  procedureName: string;
  statusLabel: string;
  range: string;
  phone: string;
  top: number;
  height: number;
  compact: boolean;
  tall: boolean;
  className: string;
  contentClass: string;
}

/**
 * Day timeline with one column per dentist (prototype `DayAgenda`). Narrow screens show
 * one dentist at a time with tabs. Presentational: emits the clicked appointment.
 */
@Component({
  selector: 'app-day-agenda',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [LucideCalendarX],
  host: { class: 'flex flex-col gap-3' },
  template: `
    @if (useTabs()) {
      <div role="group" aria-label="Odontólogo a mostrar" class="flex gap-2 overflow-x-auto pb-1">
        @for (d of dentists(); track d.id) {
          @let active = d.id === mobileDentistId();
          <button
            type="button"
            [attr.aria-pressed]="active"
            (click)="mobileDentistId.set(d.id)"
            [class]="
              cn(
                'inline-flex min-h-10 shrink-0 items-center gap-2 rounded-md border px-3 text-sm font-medium outline-none transition-colors select-none active:translate-y-px focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-card',
                active
                  ? 'border-primary bg-primary text-primary-foreground'
                  : 'border-border bg-secondary text-secondary-foreground hover:bg-secondary/80'
              )
            "
          >
            <span
              [class]="
                cn(
                  'flex size-6 items-center justify-center rounded-full text-[11px] font-semibold',
                  active ? 'bg-primary-foreground/20' : 'bg-accent text-accent-foreground'
                )
              "
              aria-hidden="true"
            >
              {{ d.initials }}
            </span>
            {{ d.name }}
          </button>
        }
      </div>
    }

    <!--
      The schedule is the one block where the reference's row/divider language is
      adapted instead of copied: a flush card (the padding of the card utility would
      break the lane geometry the two agendas rely on), hairline grid, tabular hours.
    -->
    <div
      class="w-full overflow-x-auto rounded-xl border border-border bg-card"
      [style.max-width]="singletonFrameMaxWidth()"
    >
      @if (closed() && appointments().length === 0) {
        <div class="flex flex-col items-center gap-3 px-6 py-14 text-center">
          <span
            class="flex size-11 items-center justify-center rounded-full bg-muted text-muted-foreground"
            aria-hidden="true"
          >
            <svg lucideCalendarX class="size-5"></svg>
          </span>
          <p class="text-sm font-semibold">La clínica no abre los {{ closedDayName() }}</p>
          <p class="text-xs text-muted-foreground">Elige otro día para ver la agenda.</p>
        </div>
      } @else if (appointments().length === 0) {
        <div class="flex flex-col items-center gap-3 px-6 py-14 text-center">
          <span
            class="flex size-11 items-center justify-center rounded-full bg-muted text-muted-foreground"
            aria-hidden="true"
          >
            <svg lucideCalendarX class="size-5"></svg>
          </span>
          <p class="text-sm font-semibold">No hay citas para este día</p>
          <p class="text-xs text-muted-foreground">{{ emptyHint() }}</p>
        </div>
      } @else {
        @if (closed()) {
          <p class="border-b border-border bg-muted/60 px-3 py-2 text-sm font-medium text-muted-foreground">
            La clínica no abre los {{ closedDayName() }}: solo se muestran las citas ya agendadas.
          </p>
        }
        <div class="grid" [style.grid-template-columns]="gridColumns()">
        <!-- Headers -->
        <div class="border-b border-border bg-card" aria-hidden="true"></div>
        @for (d of visibleDentists(); track d.id) {
          <div class="flex min-w-0 items-center gap-2.5 border-b border-l border-border bg-card px-3 py-2.5">
            <span
              class="flex size-9 shrink-0 items-center justify-center rounded-full bg-muted text-xs font-semibold text-foreground"
              aria-hidden="true"
            >
              {{ d.initials }}
            </span>
            <div class="flex min-w-0 flex-col leading-tight">
              <span class="truncate text-sm font-semibold">{{ d.name }}</span>
              <span class="truncate text-xs text-muted-foreground">{{ d.specialty }}</span>
            </div>
          </div>
        }

        <!-- Hour axis: the selected day's own windows. -->
        <div class="relative" [style.height.px]="axisHeight()">
          @for (h of hours(); track h) {
            <span
              class="absolute right-2 -translate-y-1/2 text-xs font-medium text-muted-foreground tabular-nums whitespace-nowrap"
              [style.top.px]="top(h)"
            >
              {{ formatTimeFromMinutes(h) }}
            </span>
          }
        </div>

        <!-- Columns -->
        @for (column of columns(); track column.dentist.id) {
          <div
            class="relative min-w-0 border-l border-border"
            role="group"
            [style.height.px]="axisHeight()"
            [attr.aria-label]="'Agenda de ' + column.dentist.name"
          >
            @for (h of hours(); track h) {
              <div class="absolute inset-x-0 border-t border-border" [style.top.px]="top(h)" aria-hidden="true"></div>
            }
            @for (h of halfHours(); track h) {
              <div
                class="absolute inset-x-0 border-t border-border/60"
                [style.top.px]="top(h + 30)"
                aria-hidden="true"
              ></div>
            }
            @if (lunchBreak(); as band) {
              <div
                class="absolute inset-x-0 flex items-center justify-center bg-muted/60"
                [style.top.px]="top(band.start)"
                [style.height.px]="band.height"
                aria-hidden="true"
              >
                <span class="rounded-sm bg-card px-2 py-0.5 text-xs font-medium text-muted-foreground">Descanso</span>
              </div>
            }
            @if (nowMinutes(); as minutes) {
              <div class="absolute inset-x-0 z-10 flex items-center" [style.top.px]="top(minutes)" aria-hidden="true">
                <span class="-ml-1.5 size-3 rounded-full bg-destructive"></span>
                <span class="h-0.5 flex-1 bg-destructive"></span>
              </div>
            }
            @for (b of column.blocks; track b.appointment.id) {
              <button
                type="button"
                (click)="selected.emit(b.appointment)"
                [attr.aria-label]="b.label"
                [class]="b.className"
                [style.top.px]="b.top + 2"
                [style.height.px]="b.height - 4"
              >
                <span [class]="b.contentClass">
                  @if (b.compact) {
                    <span class="flex items-center gap-2">
                      <span class="truncate text-sm font-semibold">{{ b.appointment.patientName }}</span>
                      <span class="truncate text-[11px] tabular-nums">{{ b.procedureName }} · {{ b.range }}</span>
                      <span class="ml-auto shrink-0 text-[11px] font-semibold tracking-wide uppercase opacity-80">{{
                        b.statusLabel
                      }}</span>
                    </span>
                  } @else {
                    <span class="flex items-center justify-between gap-2">
                      <span class="truncate text-sm font-semibold">{{ b.appointment.patientName }}</span>
                      <span class="hidden shrink-0 text-[11px] font-semibold tracking-wide uppercase opacity-80 sm:inline">{{
                        b.statusLabel
                      }}</span>
                    </span>
                    <span class="truncate text-xs tabular-nums">{{ b.procedureName }} · {{ b.range }}</span>
                    @if (b.tall) {
                      <span class="truncate text-[11px] tabular-nums opacity-80">{{ b.phone }}</span>
                    }
                  }
                </span>
              </button>
            }
          </div>
        }
        </div>
      }
    </div>
  `,
})
export class DayAgenda {
  readonly dentists = input.required<readonly Dentist[]>();
  /** Appointments of the day (any dentist; each column keeps its own). */
  readonly appointments = input.required<readonly Appointment[]>();
  /** Day on display `yyyy-mm-dd`. */
  readonly dateKey = input.required<string>();
  /** Current instant, for the "now" line. */
  readonly now = input.required<Date>();
  readonly emptyHint = input('Cambia de fecha o registra una cita nueva.');
  readonly selected = output<Appointment>();

  protected readonly cn = cn;
  protected readonly formatTimeFromMinutes = formatTimeFromMinutes;
  private readonly clinicConfig = inject(ClinicConfigService);

  /**
   * Opening windows of the day on display, from the schedule of the loaded clinic:
   * a day without windows is closed and has nothing to draw.
   */
  private readonly windows = computed(() => shiftsForDate(this.clinicConfig.clinic(), this.dateKey()));

  /** A day without windows in the schedule does not open. */
  protected readonly closed = computed(() => this.windows().length === 0);

  /** Weekday of the day on display, as the closed-day sentence names it. */
  protected readonly closedDayName = computed(() => closedDayWord(this.dateKey()));

  /**
   * Hour axis bounds. A closed day keeps the former 08:00-18:00 span so appointments
   * booked before the rule changed stay visible instead of being clipped away.
   */
  private readonly axisStart = computed(() => this.windows()[0]?.start ?? DAY_START_FALLBACK);
  private readonly axisEnd = computed(() => this.windows().at(-1)?.end ?? DAY_END_FALLBACK);
  protected readonly axisHeight = computed(
    () => (this.axisEnd() - this.axisStart()) * PX_PER_MINUTE + MARGIN * 2,
  );
  protected readonly hours = computed(() =>
    Array.from(
      { length: (this.axisEnd() - this.axisStart()) / 60 + 1 },
      (_, i) => this.axisStart() + i * 60,
    ),
  );
  protected readonly halfHours = computed(() => this.hours().slice(0, -1));

  /** The lunch band exists only between two windows; Sunday's single window has none. */
  protected readonly lunchBreak = computed(() => {
    const [morning, afternoon] = this.windows();
    return afternoon ? { start: morning.end, height: (afternoon.start - morning.end) * PX_PER_MINUTE } : null;
  });

  protected top(minutes: number): number {
    return positionFor(minutes, this.axisStart());
  }

  /** Narrow screens cannot fit several columns: one dentist at a time with tabs. */
  private readonly narrow = mediaQuery('(max-width: 1023px)');

  /** Dentist shown on narrow screens; falls back to the first one when the list changes. */
  protected readonly mobileDentistId = linkedSignal<readonly Dentist[], string>({
    source: this.dentists,
    computation: (dentists, previous) =>
      previous && dentists.some((d) => d.id === previous.value) ? previous.value : (dentists[0]?.id ?? ''),
  });

  protected readonly useTabs = computed(() => this.narrow() && this.dentists().length > 1);

  protected readonly visibleDentists = computed(() =>
    this.useTabs() ? this.dentists().filter((d) => d.id === this.mobileDentistId()) : this.dentists(),
  );

  /**
   * The frame is capped including its two 1px borders: with `border-box` the cap is the
   * content width of the tracks plus the borders, so the frame never grows past the
   * column that holds it. A `content-box` cap added the borders on top of the cap and
   * pushed the page 2px wider than the viewport on a 360px screen.
   */
  protected readonly singletonFrameMaxWidth = computed(() =>
    this.appointments().length > 0 && this.visibleDentists().length === 1
      ? SINGLETON_FRAME_MAX_WIDTH
      : null,
  );

  protected readonly gridColumns = computed(() => {
    const count = this.visibleDentists().length;
    return count <= 1
      ? `${TIME_AXIS_REM}rem minmax(0, ${SINGLE_LANE_MAX_REM}rem)`
      : `${TIME_AXIS_REM}rem repeat(${count}, minmax(0, 1fr))`;
  });

  /** Minutes of the current time when the day on display is today and within hours. */
  protected readonly nowMinutes = computed(() => {
    const now = this.now();
    const minutes = now.getHours() * 60 + now.getMinutes();
    return this.dateKey() === toDateKey(now) && minutes >= this.axisStart() && minutes <= this.axisEnd()
      ? minutes
      : null;
  });

  protected readonly columns = computed(() =>
    this.visibleDentists().map((dentist) => ({
      dentist,
      blocks: this.appointments()
        .filter((a) => a.dentistId === dentist.id)
        .map((a) => toBlock(a, this.axisStart())),
    })),
  );
}

function toBlock(appointment: Appointment, axisStart: number): Block {
  const start = toMinutes(appointment.time);
  const end = endOf(appointment);
  const procedureName = appointment.procedureName;
  // Labels come from the shared canon, never from the raw enum.
  const statusLabel = STATUS_STYLES[appointment.status].label;
  const height = (end - start) * PX_PER_MINUTE;
  // 15-minute appointments: a single line.
  const compact = height < 60;
  return {
    appointment,
    label: `${appointment.patientName}, ${procedureName}, ${formatTime(appointment.time)}, ${statusLabel}`,
    procedureName,
    statusLabel,
    range: `${formatTime(appointment.time)}-${formatTimeFromMinutes(end)}`,
    phone: formatPhone(appointment.patientPhone),
    top: positionFor(start, axisStart),
    height,
    compact,
    tall: height >= 100,
    className: cn(BLOCK_BASE, STATUS_STYLES[appointment.status].block),
    contentClass: cn(BLOCK_CONTENT, compact ? 'items-stretch justify-center py-0' : 'justify-start py-1.5'),
  };
}
