import { expect, test } from '@playwright/test';
import { displayedWeek } from './ui';

// `selectDayInPicker` walks the day strip from the week the picker prints, so the label the
// picker prints has to be read exactly: a week that crosses a month or a year boundary
// starts in the month before the one the label names.

test('reads the week the day picker prints inside one month', () => {
  expect(displayedWeek('23 - 29 de noviembre de 2026')).toEqual({
    start: '2026-11-23',
    end: '2026-11-29',
  });
});

test('reads the week the day picker prints across a month boundary', () => {
  expect(displayedWeek('30 - 6 de diciembre de 2026')).toEqual({
    start: '2026-11-30',
    end: '2026-12-06',
  });
});

test('reads the week the day picker prints across a year boundary', () => {
  expect(displayedWeek('28 - 3 de enero de 2027')).toEqual({
    start: '2026-12-28',
    end: '2027-01-03',
  });
});

test('rejects a label that is not a week range', () => {
  expect(() => displayedWeek('Semana del 23 al 29')).toThrow(
    /The day picker prints no week range/,
  );
  expect(() => displayedWeek('23 - 29 de moviembre de 2026')).toThrow(
    /names a month no calendar has/,
  );
});
