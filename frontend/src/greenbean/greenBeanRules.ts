import type { GreenBeanLot } from '../api/types';
import { isRested } from '../roasting/roastingRules';

export type LotAction = { kind: 'sort'; ready: boolean } | { kind: 'dispose' } | { kind: 'weigh' };

// Mirrors GreenBeanLot rules only to choose the buttons: sort UNSORTED after resting, dispose DEFECT, reweigh any lot with stock.
export function lotActions(lot: GreenBeanLot, today: string): LotAction[] {
  if (lot.status !== 'AVAILABLE') return [];
  const actions: LotAction[] = [];
  if (lot.grade === 'UNSORTED') actions.push({ kind: 'sort', ready: isRested(lot.restingEndDate, today) });
  if (lot.grade === 'DEFECT') actions.push({ kind: 'dispose' });
  actions.push({ kind: 'weigh' });
  return actions;
}

// Unaccounted weight is reported, not stocked (dust, chaff); negative means the outputs exceed the input.
export function unaccountedKg(inputKg?: number, goodKg?: number, defectKg?: number): number | null {
  if (inputKg === undefined) return null;
  return Math.round((inputKg - (goodKg ?? 0) - (defectKg ?? 0)) * 1000) / 1000;
}
