import { afterEach, expect, it, vi } from 'vitest';
import { addDays, dayMonthYear, monthRange, today } from './dates';

afterEach(() => vi.useRealTimers());

it('uses the local date rather than the UTC date', () => {
  vi.useFakeTimers();
  vi.setSystemTime(new Date(2026, 10, 29, 0, 30));

  expect(today()).toBe('2026-11-29');
});

it('ends a month on its real last day, including a leap February', () => {
  expect(monthRange('2026-11')).toEqual({ from: '2026-11-01', to: '2026-11-30' });
  expect(monthRange('2028-02')).toEqual({ from: '2028-02-01', to: '2028-02-29' });
  expect(monthRange('2026-12')).toEqual({ from: '2026-12-01', to: '2026-12-31' });
});

it('adds days across a month end without slipping a day in UTC', () => {
  expect(addDays('2026-11-27', 7)).toBe('2026-12-04');
  expect(addDays('2026-12-31', 1)).toBe('2027-01-01');
  expect(dayMonthYear('2026-11-20')).toBe('20/11/2026');
});
