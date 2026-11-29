import type { ClinicConfig, ClinicShift } from '../clinic/clinic-config.service';
import { Shift } from '../models';
import { fromDateKey } from '../domain/dates';
import { toMinutes } from '../domain/time';

/** Sunday's `dayOfWeek` in the API contract: 1 = Monday … 7 = Sunday. */
const SUNDAY = 7;

/**
 * The API sends the windows as `HH:mm` text; the UI maths works in minutes from
 * midnight (`end` exclusive). Converted here, at the boundary, on purpose (S4).
 */
export function toShift(shift: ClinicShift): Shift {
  return { name: shift.name, start: toMinutes(shift.start), end: toMinutes(shift.end) };
}

/**
 * UI opening windows of a weekday (`Date#getDay()` index, 0 = Sunday), read from the
 * schedule the loaded clinic delivered. Empty when the schedule has no windows for
 * that day, and while the configuration is not loaded yet. Availability itself is
 * always owned by the API: this is only what the screens draw (S3).
 */
export function shiftsForDay(clinic: ClinicConfig | null, day: number): readonly Shift[] {
  const dayOfWeek = day === 0 ? SUNDAY : day;
  const shifts = clinic?.schedule.find((entry) => entry.dayOfWeek === dayOfWeek)?.shifts ?? [];
  return shifts.map(toShift);
}

/** Opening windows of the day a `yyyy-mm-dd` key falls on. Empty when the clinic is closed. */
export function shiftsForDate(clinic: ClinicConfig | null, dateKey: string): readonly Shift[] {
  return shiftsForDay(clinic, fromDateKey(dateKey).getDay());
}

/** `wa.me` link of a clinic WhatsApp number: the digits only, no punctuation. */
export function whatsappLink(whatsapp: string): string {
  return 'https://wa.me/' + whatsapp.replace(/\D/g, '');
}
