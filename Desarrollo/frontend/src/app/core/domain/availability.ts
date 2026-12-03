import type { ClinicConfig } from '../clinic/clinic-config.service';
import { shiftsForDate } from '../config/clinic';
import { Appointment, AppointmentStatus } from '../models';
import { endOf } from './catalog';
import { toDateKey } from './dates';
import { toHhmm, toMinutes } from './time';

/** Statuses that occupy a slot and count as the patient's active appointment. */
export const ACTIVE_STATUSES: readonly AppointmentStatus[] = [
  'Pendiente',
  'Confirmada',
  'Reprogramada',
];

export function isActiveStatus(status: AppointmentStatus): boolean {
  return ACTIVE_STATUSES.includes(status);
}

/**
 * Days with opening windows in the loaded schedule: for Villadent, Monday to Friday
 * and Sunday. Which slots exist is still decided by the API (S3); the schedule of the
 * configuration only says whether the screens draw the day as open.
 */
export function isWorkingDay(clinic: ClinicConfig | null, dateKey: string): boolean {
  return shiftsForDate(clinic, dateKey).length > 0;
}

export function isPastDate(dateKey: string, now: Date): boolean {
  return dateKey < toDateKey(now);
}

export interface SlotQuery {
  /** Loaded clinic configuration: its schedule delimits the windows of the day. */
  clinic: ClinicConfig | null;
  dentistId: string;
  date: string;
  durationMinutes: number;
  appointments: readonly Appointment[];
  now: Date;
  /** Appointment being rescheduled: its own slot does not count as busy. */
  excludeAppointmentId?: string;
}

/**
 * Two half-open windows `[start, end)` and `[otherStart, otherEnd)` of the day, in minutes,
 * overlap. `availableSlots` uses it to discard starts that hit a busy appointment; the picker
 * uses the same predicate to hide the starts the chosen hour already occupies (A15), so both
 * sides decide «these two windows collide» identically.
 */
export function overlapsRange(
  start: number,
  end: number,
  otherStart: number,
  otherEnd: number,
): boolean {
  return start < otherEnd && end > otherStart;
}

/**
 * Start times (`HH:MM`) where the whole procedure fits inside a window of that
 * date's day without overlapping another active appointment of the SAME dentist.
 * Starts jump by the procedure's own duration — a 60-minute procedure offers 08:00,
 * 09:00 and 10:00 — so the list belongs to every clinic and every duration without a
 * hardcoded step. Closed days, past dates and already-started times today offer nothing.
 */
export function availableSlots(query: SlotQuery): string[] {
  const { clinic, dentistId, date, durationMinutes, appointments, now, excludeAppointmentId } = query;
  if (!isWorkingDay(clinic, date) || isPastDate(date, now)) return [];

  const busy = appointments.filter(
    (a) =>
      a.dentistId === dentistId &&
      a.date === date &&
      a.id !== excludeAppointmentId &&
      isActiveStatus(a.status),
  );

  const isToday = date === toDateKey(now);
  const nowMinutes = now.getHours() * 60 + now.getMinutes();

  const free: string[] = [];
  for (const shift of shiftsForDate(clinic, date)) {
    for (
      let start = shift.start;
      start + durationMinutes <= shift.end;
      start += durationMinutes
    ) {
      if (isToday && start <= nowMinutes) continue;
      const end = start + durationMinutes;
      const overlaps = busy.some((a) => overlapsRange(start, end, toMinutes(a.time), endOf(a)));
      if (!overlaps) free.push(toHhmm(start));
    }
  }
  return free;
}

export function isSlotAvailable(query: SlotQuery & { time: string }): boolean {
  return availableSlots(query).includes(query.time);
}

/**
 * Whether another start of the same day overlaps the chosen one for a procedure of
 * `durationMinutes`. The picker keeps offering the free starts the API returned, but
 * once the patient picks one, the starts that would collide with it must disappear.
 * The chosen start used as `candidate` overlaps itself by definition; callers keep it.
 */
export function startsOverlap(candidate: string, chosen: string, durationMinutes: number): boolean {
  const candidateStart = toMinutes(candidate);
  const chosenStart = toMinutes(chosen);
  return candidateStart < chosenStart + durationMinutes && chosenStart < candidateStart + durationMinutes;
}
