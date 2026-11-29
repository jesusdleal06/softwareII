import { ClinicConfig } from '../clinic/clinic-config.service';
import { toShift, whatsappLink, shiftsForDay, shiftsForDate, scheduleLines } from './clinic';
import { VILLADENT } from '../../shared/testing/clinic-config.fixture';

// Wednesday 2026-10-14, the project's fixture instant.
const FRIDAY = '2026-10-16';
const SATURDAY = '2026-10-17';
const SUNDAY = '2026-10-18';

describe('clinic schedule helpers', () => {
  it('converts the HH:mm text of the API to the minutes the UI maths uses', () => {
    expect(toShift({ name: 'Tarde', start: '14:30', end: '18:05' })).toEqual({
      name: 'Tarde',
      start: 14 * 60 + 30,
      end: 18 * 60 + 5,
    });
  });

  it('reads the opening windows of a weekday from the loaded schedule', () => {
    expect(shiftsForDay(VILLADENT, 1)).toEqual([
      { name: 'Mañana', start: 8 * 60, end: 12 * 60 },
      { name: 'Tarde', start: 14 * 60, end: 18 * 60 },
    ]);
    expect(shiftsForDay(VILLADENT, 5)).toEqual(shiftsForDay(VILLADENT, 1)); // viernes
  });

  it('reads Sunday from `dayOfWeek` 7 and keeps Saturday closed', () => {
    expect(shiftsForDay(VILLADENT, 0)).toEqual([{ name: 'Mañana', start: 8 * 60, end: 13 * 60 }]);
    expect(shiftsForDay(VILLADENT, 6)).toEqual([]);
  });

  it('treats a weekday the schedule does not mention as closed', () => {
    const onlyMonday: ClinicConfig = {
      ...VILLADENT,
      schedule: [{ dayOfWeek: 1, shifts: [{ name: 'Mañana', start: '08:00', end: '12:00' }] }],
    };
    expect(shiftsForDay(onlyMonday, 3)).toEqual([]);
  });

  it('offers no windows while the clinic configuration is not loaded', () => {
    expect(shiftsForDay(null, 1)).toEqual([]);
    expect(shiftsForDate(null, FRIDAY)).toEqual([]);
  });

  it('derives the weekday of a date key from the calendar', () => {
    expect(shiftsForDate(VILLADENT, FRIDAY)).toEqual(shiftsForDay(VILLADENT, 5));
    expect(shiftsForDate(VILLADENT, SATURDAY)).toEqual([]);
    expect(shiftsForDate(VILLADENT, SUNDAY)).toEqual(shiftsForDay(VILLADENT, 0));
  });

  it('builds the wa.me link from the digits of the WhatsApp number only', () => {
    expect(whatsappLink('+57 314 4223133')).toBe('https://wa.me/573144223133');
  });
});

describe('clinic schedule display lines', () => {
  it('formats the windows of a single open day', () => {
    const saturdayOnly: ClinicConfig = {
      ...VILLADENT,
      schedule: [{ dayOfWeek: 6, shifts: [{ name: 'Mañana', start: '08:00', end: '12:00' }] }],
    };
    expect(scheduleLines(saturdayOnly)).toEqual(['Sábado: 8:00 AM - 12:00 PM']);
  });

  it('groups consecutive weekdays that share the same windows into one range', () => {
    expect(scheduleLines(VILLADENT)).toEqual([
      'Lunes a viernes: 8:00 AM - 12:00 PM y 2:00 PM - 6:00 PM',
      'Domingo: 8:00 AM - 1:00 PM',
    ]);
  });

  it('joins the several windows of one day with «y»', () => {
    const mondayOnly: ClinicConfig = {
      ...VILLADENT,
      schedule: [
        {
          dayOfWeek: 1,
          shifts: [
            { name: 'Mañana', start: '08:00', end: '12:00' },
            { name: 'Tarde', start: '14:00', end: '18:00' },
          ],
        },
      ],
    };
    expect(scheduleLines(mondayOnly)).toEqual(['Lunes: 8:00 AM - 12:00 PM y 2:00 PM - 6:00 PM']);
  });

  it('names two consecutive open days with «y» instead of a range', () => {
    const weekend: ClinicConfig = {
      ...VILLADENT,
      schedule: [
        { dayOfWeek: 6, shifts: [{ name: 'Mañana', start: '08:00', end: '13:00' }] },
        { dayOfWeek: 7, shifts: [{ name: 'Mañana', start: '08:00', end: '13:00' }] },
      ],
    };
    expect(scheduleLines(weekend)).toEqual(['Sábado y domingo: 8:00 AM - 1:00 PM']);
  });

  it('offers no line for a closed day, an empty schedule or a clinic not loaded yet', () => {
    // Villadent's Saturday arrives with no windows, so it is left out of its two lines.
    expect(scheduleLines(VILLADENT)).toHaveLength(2);
    expect(scheduleLines(VILLADENT).join('\n')).not.toContain('Sábado');
    expect(scheduleLines({ ...VILLADENT, schedule: [] })).toEqual([]);
    expect(scheduleLines(null)).toEqual([]);
  });
});
