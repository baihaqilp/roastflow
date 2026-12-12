import { afterEach, expect, it, vi } from 'vitest';
import { monthRange, today } from './dates';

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
