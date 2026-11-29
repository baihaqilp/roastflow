import { expect, it } from 'vitest';
import { packagingLossKg, packedGrams } from './packagingRules';

it('works in whole grams so the preview has no rounding noise', () => {
  expect(packedGrams(8, 250)).toBe(2000);
  expect(packagingLossKg(2.08, 8, 250)).toBe(0.08);
  expect(packagingLossKg(0.231, 7, 33)).toBe(0);
});

it('reports a negative loss so the form can say too little was taken', () => {
  expect(packagingLossKg(0.99, 4, 250)).toBe(-0.01);
});

it('has nothing to show until pieces, product and weight are known', () => {
  expect(packagingLossKg(undefined, 8, 250)).toBeNull();
  expect(packagingLossKg(2, undefined, 250)).toBeNull();
  expect(packedGrams(8, undefined)).toBeNull();
});
