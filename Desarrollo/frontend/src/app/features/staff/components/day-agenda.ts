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
/**
 * The lunch break is one compact row instead of two hours of empty axis: the vertical
 * scale skips the hours between the two windows and states them in that row, which is
 * what makes the morning and the afternoon meet without a hole in the agenda.
 */
const BREAK_ROW_HEIGHT = 40;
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
/**
 * The same block in the compact table: it lives in the flow of its cell instead of being
 * positioned on a timeline, so the status hairline and fill are the only geometry it keeps.
 */
const CARD_BASE =
  'w-full rounded-md border px-2 py-1.5 text-left leading-tight outline-none transition-colors hover:brightness-95 active:brightness-90 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-card';

/** The hours a break removes from the scale: the clinic is closed between them. */
interface LunchSpan {
  start: number;
  end: number;
}

/**
 * Pixels the compressed break row takes out of the scale above this minute. Minutes
 * before the break keep their proportional position, so the morning is untouched; the
 * afternoon shifts up by the hours the break no longer occupies, minus its own row.
 */
function breakShrink(minutes: number, lunch: LunchSpan | null): number {
  if (!lunch || minutes < lunch.end) return 0;
  return (lunch.end - lunch.start) * PX_PER_MINUTE - BREAK_ROW_HEIGHT;
}

/**
 * The timeline starts exactly on the first hour and ends on the last one: no outer margin,
 * so no empty band shows up above the opening hour or under the closing one. The first and
 * last labels are anchored to their own line instead of centred on it, which is what the
 * margin used to buy.
 */
function positionFor(minutes: number, axisStart: number, lunch: LunchSpan | null): number {
  return (minutes - axisStart) * PX_PER_MINUTE - breakShrink(minutes, lunch);
}

/**
 * Clock without the meridiem, for a range that lives in the hour axis: the axis already
 * names AM and PM on the hours around it, and `12:00 PM a 2:00 PM` does not fit the
 * column the other hour labels use.
 */
function clockOf(minutes: number): string {
  const hours = Math.floor(minutes / 60) % 24;
  return `${hours % 12 === 0 ? 12 : hours % 12}:${String(minutes % 60).padStart(2, '0')}`;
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
  /** The same block as a cell card of the compact table, with no absolute position. */
  cardClass: string;
}

/** One row of the compact table: an hour with something in it, or the lunch break. */
interface AgendaRow {
  minute: number;
  kind: 'hour' | 'break';
  /** Hour of the row, as the axis words it; the break has none. */
  label: string;
  /** Range of the break, `12:00-2:00`. */
  range: string;
  cells: ReadonlyArray<{ dentist: Dentist; blocks: readonly Block[] }>;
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
        @if (compact()) {
          <!-- The compact table: one row per hour with something in it, plus the break.
               Empty cells stay so the columns keep their alignment. -->
          <div class="grid" [style.grid-template-columns]="gridColumns()" data-testid="agenda-compacta">
            <div class="border-b border-border bg-card" aria-hidden="true"></div>
            @for (d of visibleDentists(); track d.id) {
              <div
                data-testid="odontologo"
                class="flex min-w-0 items-center gap-2.5 border-b border-l border-border bg-card px-3 py-2.5"
              >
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
            @for (row of compactRows(); track row.kind + '-' + row.minute) {
              @if (row.kind === 'break') {
                <div
                  data-testid="descanso"
                  class="relative col-span-full h-10 border-t border-border bg-muted"
                >
                  <span
                    class="absolute inset-y-0 left-0 flex items-center justify-end pr-2 text-xs font-medium tabular-nums whitespace-nowrap text-muted-foreground"
                    [style.width.rem]="axisRem"
                  >
                    {{ row.range }}
                  </span>
                  <span class="absolute inset-0 flex items-center justify-center text-xs font-semibold text-foreground">
                    Descanso
                  </span>
                </div>
              } @else {
                <div
                  data-testid="hora"
                  class="flex items-start justify-end border-t border-border py-2 pr-2 text-xs font-medium tabular-nums whitespace-nowrap text-muted-foreground"
                >
                  {{ row.label }}
                </div>
                @for (cell of row.cells; track cell.dentist.id) {
                  <div
                    class="flex min-w-0 flex-col gap-1.5 border-t border-l border-border p-1.5"
                    role="group"
                    [attr.aria-label]="'Citas de ' + cell.dentist.name + ' a las ' + row.label"
                  >
                    @for (b of cell.blocks; track b.appointment.id) {
                      <button
                        type="button"
                        (click)="selected.emit(b.appointment)"
                        [attr.aria-label]="b.label"
                        [class]="b.cardClass"
                      >
                        <span class="flex items-center justify-between gap-2">
                          <span class="truncate text-sm font-semibold">{{ b.appointment.patientName }}</span>
                          <span
                            class="hidden shrink-0 text-[11px] font-semibold tracking-wide uppercase opacity-80 sm:inline"
                            >{{ b.statusLabel }}</span
                          >
                        </span>
                        <span class="block truncate text-xs tabular-nums">{{ b.procedureName }} · {{ b.range }}</span>
                      </button>
                    }
                  </div>
                }
              }
            }
          </div>
        } @else {
        <div class="relative grid" [style.grid-template-columns]="gridColumns()">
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

        <!-- Everything under the headers shares one coordinate system: the axis, the lanes
             and the break row, so the row lands on its hour instead of on the header. -->
        <div class="relative [grid-column:1/-1]">
        <div class="grid" [style.grid-template-columns]="gridColumns()">
        <!-- Hour axis: the selected day's own windows. -->
        <div class="relative" [style.height.px]="axisHeight()">
          @for (h of hours(); track h; let first = $first, last = $last) {
            <span
              [class]="
                cn(
                  'absolute right-2 text-xs font-medium text-muted-foreground tabular-nums whitespace-nowrap',
                  anchorsToTop(h, first) || last ? '' : '-translate-y-1/2',
                  last && !anchorsToTop(h, first) ? '-translate-y-full' : ''
                )
              "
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
        @if (lunchBreak(); as band) {
          <!-- One row for the whole agenda: the lanes and the axis skip the hours the
               clinic closes, and this row states them instead of two hours of empty grid. -->
          <div
            data-testid="descanso"
            class="absolute inset-x-0 z-10 border-y border-border bg-muted"
            [style.top.px]="band.top"
            [style.height.px]="band.height"
            aria-hidden="true"
          >
            <!-- The range lives in the hour axis, right-aligned like every other hour. -->
            <span
              class="absolute inset-y-0 left-0 flex items-center justify-end pr-2 text-xs font-medium tabular-nums whitespace-nowrap text-muted-foreground"
              [style.width.rem]="axisRem"
            >
              {{ band.range }}
            </span>
            <!-- The word is centred on the whole table, not on the lanes. -->
            <span class="absolute inset-0 flex items-center justify-center text-xs font-semibold text-foreground">
              Descanso
            </span>
          </div>
        }
        </div>
        </div>
        }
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
  readonly emptyHint = input('Cambia de fecha o registra una cita nueva.');
  /** Compact table by default: only the hours somebody works, plus the break. The page
   * that owns the screen decides with its toolbar switch, so this stays presentational. */
  readonly compact = input(true);
  readonly selected = output<Appointment>();

  protected readonly cn = cn;
  /** Width of the hour axis, so the break row's text lines up with the lanes. */
  protected readonly axisRem = TIME_AXIS_REM;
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
  protected readonly axisHeight = computed(() => {
    const span = (this.axisEnd() - this.axisStart()) * PX_PER_MINUTE;
    const band = this.lunchBreak();
    const skipped = band ? (band.end - band.start) * PX_PER_MINUTE - BREAK_ROW_HEIGHT : 0;
    return span - skipped;
  });
  protected readonly hours = computed(() => {
    const band = this.lunchBreak();
    return Array.from(
      { length: (this.axisEnd() - this.axisStart()) / 60 + 1 },
      (_, i) => this.axisStart() + i * 60,
    ).filter((h) => !band || h < band.start || h >= band.end);
  });
  protected readonly halfHours = computed(() => this.hours().slice(0, -1));

  /**
   * The lunch break, as the one row that replaces the two hours between the two windows.
   * A day with a single window (Sunday) has no break at all.
   */
  protected readonly lunchBreak = computed(() => {
    const [morning, afternoon] = this.windows();
    if (!afternoon) return null;
    return {
      start: morning.end,
      end: afternoon.start,
      top: positionFor(morning.end, this.axisStart(), null),
      height: BREAK_ROW_HEIGHT,
      range: `${clockOf(morning.end)}-${clockOf(afternoon.start)}`,
    };
  });

  protected top(minutes: number): number {
    return positionFor(minutes, this.axisStart(), this.lunchBreak());
  }

  /**
   * Whether the hour label hangs from its own line instead of being centred on it: the
   * first hour has no room above, and the hour that closes the break shares its line with
   * the bottom edge of the break row, which would cover the top half of a centred label.
   */
  protected anchorsToTop(minutes: number, first: boolean): boolean {
    const band = this.lunchBreak();
    return first || (band !== null && minutes === band.end);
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

  protected readonly columns = computed(() => {
    const lunch = this.lunchBreak();
    return this.visibleDentists().map((dentist) => ({
      dentist,
      blocks: this.appointments()
        .filter((a) => a.dentistId === dentist.id)
        .map((a) => toBlock(a, this.axisStart(), lunch)),
    }));
  });

  /**
   * The compact table: one row per hour that has at least one appointment, sorted by the
   * hour, plus the break as a row of its own. Every dentist gets a cell in every row, empty
   * when nothing happens there, so the columns never lose their alignment.
   *
   * <p>An appointment belongs to the hour it starts in, also when it ends later: the row
   * states the start, and the card carries its own range.
   */
  protected readonly compactRows = computed<readonly AgendaRow[]>(() => {
    const byHour = new Map<number, Map<string, Block[]>>();
    for (const column of this.columns()) {
      for (const block of column.blocks) {
        const hour = Math.floor(toMinutes(block.appointment.time) / 60) * 60;
        const cells = byHour.get(hour) ?? new Map<string, Block[]>();
        cells.set(column.dentist.id, [...(cells.get(column.dentist.id) ?? []), block]);
        byHour.set(hour, cells);
      }
    }
    const rows: AgendaRow[] = [...byHour.keys()].sort((a, b) => a - b).map((minute) => ({
      minute,
      kind: 'hour' as const,
      label: formatTimeFromMinutes(minute),
      range: '',
      cells: this.visibleDentists().map((dentist) => ({
        dentist,
        blocks: [...(byHour.get(minute)?.get(dentist.id) ?? [])].sort(
          (a, b) => toMinutes(a.appointment.time) - toMinutes(b.appointment.time),
        ),
      })),
    }));
    const band = this.lunchBreak();
    if (band) {
      rows.push({ minute: band.start, kind: 'break', label: '', range: band.range, cells: [] });
      rows.sort((a, b) => a.minute - b.minute);
    }
    return rows;
  });
}

function toBlock(appointment: Appointment, axisStart: number, lunch: LunchSpan | null): Block {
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
    top: positionFor(start, axisStart, lunch),
    height,
    compact,
    tall: height >= 100,
    className: cn(BLOCK_BASE, STATUS_STYLES[appointment.status].block),
    contentClass: cn(BLOCK_CONTENT, compact ? 'items-stretch justify-center py-0' : 'justify-start py-1.5'),
    cardClass: cn(CARD_BASE, STATUS_STYLES[appointment.status].block),
  };
}
