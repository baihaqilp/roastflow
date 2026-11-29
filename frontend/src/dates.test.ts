import { afterEach, expect, it, vi } from 'vitest';
import { today } from './dates';

afterEach(() => vi.useRealTimers());

it('uses the local date rather than the UTC date', () => {
  vi.useFakeTimers();
  vi.setSystemTime(new Date(2026, 10, 29, 0, 30));

  expect(today()).toBe('2026-11-29');
});
