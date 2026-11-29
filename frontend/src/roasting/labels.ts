import type { AdjustmentReason, RoastLevel } from '../api/types';

export const ROAST_LEVEL_LABELS: Record<RoastLevel, string> = {
  LIGHT: 'Light',
  MEDIUM_LIGHT: 'Medium light',
  MEDIUM: 'Medium',
  MEDIUM_DARK: 'Medium dark',
  DARK: 'Dark',
};

export const ADJUSTMENT_REASON_LABELS: Record<AdjustmentReason, string> = {
  MOISTURE_LOSS: 'Susut kadar air',
  SPILLAGE: 'Tumpah / tercecer',
  INPUT_ERROR: 'Salah catat',
  OTHER: 'Lainnya',
};
