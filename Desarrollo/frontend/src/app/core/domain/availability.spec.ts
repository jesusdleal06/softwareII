import {
  ACTIVE_STATUSES,
  availableSlots,
  isPastDate,
  isSlotAvailable,
  isWorkingDay,
  overlapsRange,
  startsOverlap,
} from './availability';
import { makeAppointment } from '../testing/appointment.fixture';
import { VILLADENT } from '../../shared/testing/clinic-config.fixture';

// Reference "now": Wednesday 2026-10-14 at 09:10 local time.
const NOW = new Date(2026, 9, 14, 9, 10);
const THURSDAY = '2026-10-15';
const SUNDAY = '2026-10-18';

describe('availability', () => {
  it('considers Pendiente, Confirmada and Reprogramada as active', () => {
    expect(ACTIVE_STATUSES).toEqual(['Pendiente', 'Confirmada', 'Reprogramada']);
  });

  it('treats Saturday as closed and Sunday as working, and earlier dates as past', () => {
    expect(isWorkingDay(VILLADENT, '2026-10-16')).toBe(true); // viernes
    expect(isWorkingDay(VILLADENT, '2026-10-17')).toBe(false); // sábado: la clínica no abre
    expect(isWorkingDay(VILLADENT, SUNDAY)).toBe(true); // domingo 08:00-13:00
    expect(isPastDate('2026-10-13', NOW)).toBe(true);
    expect(isPastDate('2026-10-14', NOW)).toBe(false);
  });

  it('offers every 30-minute start that fits inside the morning and afternoon shifts', () => {
    const slots = availableSlots({
      clinic: VILLADENT,
      dentistId: 'd1',
      date: THURSDAY,
      durationMinutes: 90,
      appointments: [],
      now: NOW,
    });
    expect(slots).toEqual([
      '08:00',
      '08:30',
      '09:00',
      '09:30',
      '10:00',
      '10:30',
      '14:00',
      '14:30',
      '15:00',
      '15:30',
      '16:00',
      '16:30',
    ]);
  });

  it('previews only the Sunday window: 08:00 to 12:30, nothing in the afternoon', () => {
    const base = { clinic: VILLADENT, dentistId: 'd1', date: SUNDAY, appointments: [], now: NOW };
    expect(availableSlots({ ...base, durationMinutes: 30 })).toEqual([
      '08:00',
      '08:30',
      '09:00',
      '09:30',
      '10:00',
      '10:30',
      '11:00',
      '11:30',
      '12:00',
      '12:30',
    ]);
    // A 60-minute procedure no longer fits at 12:30.
    expect(availableSlots({ ...base, durationMinutes: 60 }).at(-1)).toBe('12:00');
  });

  it('keeps each dentist agenda independent', () => {
    const appointments = [makeAppointment({ dentistId: 'd1', date: THURSDAY, time: '08:00' })];
    const opts = { clinic: VILLADENT, date: THURSDAY, durationMinutes: 30, appointments, now: NOW };
    expect(availableSlots({ ...opts, dentistId: 'd1' })).not.toContain('08:00');
    expect(availableSlots({ ...opts, dentistId: 'd2' })).toContain('08:00');
  });

  it('only offers a slot when the full procedure fits before the next appointment', () => {
    // d1 busy 10:00-10:30; a 60-minute procedure cannot start at 09:30 but can at 09:00.
    const appointments = [makeAppointment({ date: THURSDAY, time: '10:00', procedureId: 'p1' })];
    const slots = availableSlots({
      clinic: VILLADENT,
      dentistId: 'd1',
      date: THURSDAY,
      durationMinutes: 60,
      appointments,
      now: NOW,
    });
    expect(slots).toContain('09:00');
    expect(slots).not.toContain('09:30');
    expect(slots).not.toContain('10:00');
    expect(slots).toContain('10:30');
  });

  it('blocks starts that overlap the tail of a longer appointment', () => {
    // Exodoncia (60 min) at 14:00 occupies 14:00-15:00.
    const appointments = [makeAppointment({ date: THURSDAY, time: '14:00', procedureId: 'p4', durationMinutes: 60 })];
    const slots = availableSlots({
      clinic: VILLADENT,
      dentistId: 'd1',
      date: THURSDAY,
      durationMinutes: 30,
      appointments,
      now: NOW,
    });
    expect(slots).not.toContain('14:30');
    expect(slots).toContain('15:00');
  });

  it('frees the slot of cancelled (and other inactive) appointments', () => {
    const appointments = [
      makeAppointment({ id: 'a', date: THURSDAY, time: '08:00', status: 'Cancelada' }),
      makeAppointment({ id: 'b', date: THURSDAY, time: '09:00', status: 'No asistió' }),
      makeAppointment({ id: 'c', date: THURSDAY, time: '10:00', status: 'Atendida' }),
    ];
    const slots = availableSlots({
      clinic: VILLADENT,
      dentistId: 'd1',
      date: THURSDAY,
      durationMinutes: 30,
      appointments,
      now: NOW,
    });
    expect(slots).toEqual(expect.arrayContaining(['08:00', '09:00', '10:00']));
  });

  it('ignores the appointment being rescheduled', () => {
    const appointments = [makeAppointment({ id: 'r1', date: THURSDAY, time: '08:00' })];
    const base = { clinic: VILLADENT, dentistId: 'd1', date: THURSDAY, durationMinutes: 30, appointments, now: NOW };
    expect(availableSlots(base)).not.toContain('08:00');
    expect(availableSlots({ ...base, excludeAppointmentId: 'r1' })).toContain('08:00');
  });

  it('returns nothing for Saturdays and past dates', () => {
    const base = { clinic: VILLADENT, dentistId: 'd1', durationMinutes: 30, appointments: [], now: NOW };
    expect(availableSlots({ ...base, date: '2026-10-17' })).toEqual([]);
    expect(availableSlots({ ...base, date: '2026-10-13' })).toEqual([]);
  });

  it('skips today slots that already started', () => {
    const slots = availableSlots({
      clinic: VILLADENT,
      dentistId: 'd1',
      date: '2026-10-14',
      durationMinutes: 30,
      appointments: [],
      now: NOW,
    });
    expect(slots[0]).toBe('09:30');
    expect(slots).not.toContain('09:00');
  });

  it('CP-RF04-06: two starts overlap when their procedure intervals cross', () => {
    expect(startsOverlap('08:30', '08:00', 60)).toBe(true);
    expect(startsOverlap('09:00', '08:00', 60)).toBe(false);
    expect(startsOverlap('07:30', '08:00', 30)).toBe(false);
    expect(startsOverlap('08:15', '08:00', 30)).toBe(true);
  });

  it('checks a single slot', () => {
    const appointments = [makeAppointment({ date: THURSDAY, time: '08:00' })];
    const base = { clinic: VILLADENT, dentistId: 'd1', date: THURSDAY, durationMinutes: 30, appointments, now: NOW };
    expect(isSlotAvailable({ ...base, time: '08:00' })).toBe(false);
    expect(isSlotAvailable({ ...base, time: '08:30' })).toBe(true);
    expect(isSlotAvailable({ ...base, time: '08:15' })).toBe(false);
  });

  // The predicate `availableSlots` uses to discard busy starts, now shared with the picker
  // so both sides decide «these two windows collide» the same way.
  it('reports two half-open [start, end) windows that collide', () => {
    // 08:00-08:30 and 08:30-09:00 touch but do not overlap.
    expect(overlapsRange(480, 510, 510, 540)).toBe(false);
    expect(overlapsRange(510, 540, 480, 510)).toBe(false);
    // One shared minute is a collision, in both directions.
    expect(overlapsRange(480, 540, 510, 570)).toBe(true);
    expect(overlapsRange(510, 570, 480, 540)).toBe(true);
    // Identical and fully contained windows collide too.
    expect(overlapsRange(480, 540, 480, 540)).toBe(true);
    expect(overlapsRange(480, 570, 500, 520)).toBe(true);
  });
});
