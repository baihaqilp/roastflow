// Client hints only: the server checks resting, the sorting date and the weights again on every roast.

// ISO dates (YYYY-MM-DD) compare correctly as strings.
export function isRested(restingEndDate: string | undefined, roastDate: string): boolean {
  return restingEndDate !== undefined && restingEndDate <= roastDate;
}

// Shown as an estimate while typing; the stored loss is computed by the server from the same measured weights.
export function roastLossPercent(inputKg: number | undefined, outputKg: number | undefined): number | null {
  if (!inputKg || outputKg === undefined || outputKg <= 0 || outputKg >= inputKg) return null;
  return Math.round(((inputKg - outputKg) / inputKg) * 10000) / 100;
}
