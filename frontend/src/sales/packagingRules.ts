// Whole grams, so 8 x 250 g against 2.08 kg never shows a floating-point loss like 0.0799999.
export function packedGrams(pcs: number | undefined, netWeightG: number | undefined): number | null {
  if (!pcs || !netWeightG) return null;
  return pcs * netWeightG;
}

// Preview only; the server computes the loss it stores and refuses a negative one.
export function packagingLossKg(usedKg: number | undefined, pcs: number | undefined, netWeightG: number | undefined): number | null {
  const packed = packedGrams(pcs, netWeightG);
  if (packed === null || usedKg === undefined) return null;
  return (Math.round(usedKg * 1000) - packed) / 1000;
}
