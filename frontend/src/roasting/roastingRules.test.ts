import { isRested, roastLossPercent } from './roastingRules';

describe('isRested', () => {
  it('is ready on the resting end date itself', () => {
    expect(isRested('2026-11-14', '2026-11-14')).toBe(true);
  });

  it('is not ready before the resting end date or without one', () => {
    expect(isRested('2026-11-15', '2026-11-14')).toBe(false);
    expect(isRested(undefined, '2026-11-14')).toBe(false);
  });
});

describe('roastLossPercent', () => {
  it('rounds to two decimals like the server', () => {
    expect(roastLossPercent(1.25, 1.01)).toBe(19.2);
    expect(roastLossPercent(3, 2.5)).toBe(16.67);
  });

  it('gives no estimate for impossible weights', () => {
    expect(roastLossPercent(1, 1)).toBeNull();
    expect(roastLossPercent(1, 1.2)).toBeNull();
    expect(roastLossPercent(undefined, 0.8)).toBeNull();
    expect(roastLossPercent(1, 0)).toBeNull();
  });
});
