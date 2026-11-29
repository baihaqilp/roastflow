import type { GreenBeanLot } from '../api/types';
import { lotActions, unaccountedKg } from './greenBeanRules';

const lot = (overrides: Partial<GreenBeanLot>): GreenBeanLot => ({
  status: 'AVAILABLE',
  grade: 'UNSORTED',
  restingEndDate: '2026-11-01',
  ...overrides,
});

describe('lotActions', () => {
  it('offers sorting for unsorted lots, ready only after resting', () => {
    expect(lotActions(lot({}), '2026-11-29')).toEqual([{ kind: 'sort', ready: true }, { kind: 'weigh' }]);
    expect(lotActions(lot({ restingEndDate: '2026-12-10' }), '2026-11-29')[0]).toEqual({ kind: 'sort', ready: false });
  });

  it('offers disposition only for DEFECT lots', () => {
    expect(lotActions(lot({ grade: 'DEFECT' }), '2026-11-29')).toEqual([{ kind: 'dispose' }, { kind: 'weigh' }]);
    expect(lotActions(lot({ grade: 'GOOD' }), '2026-11-29')).toEqual([{ kind: 'weigh' }]);
  });

  it('offers nothing for depleted lots', () => {
    expect(lotActions(lot({ status: 'DEPLETED' }), '2026-11-29')).toEqual([]);
  });
});

describe('unaccountedKg', () => {
  it('reports what neither GOOD nor DEFECT took, without float noise', () => {
    expect(unaccountedKg(5, 4.2, 0.6)).toBe(0.2);
    expect(unaccountedKg(10, 10, undefined)).toBe(0);
  });

  it('turns negative when the outputs exceed the input', () => {
    expect(unaccountedKg(5, 4.5, 1)).toBe(-0.5);
    expect(unaccountedKg(undefined, 1, 1)).toBeNull();
  });
});
