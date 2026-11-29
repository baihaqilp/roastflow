import type { ProcessingMethod, ProcessingStatus, ProcessingStepType } from '../api/types';

export const METHOD_LABELS: Record<ProcessingMethod, string> = {
  NATURAL: 'Natural',
  HONEY: 'Honey',
  WASHED: 'Washed',
  ANAEROBIC_NATURAL: 'Anaerobic natural',
};

export const STEP_LABELS: Record<ProcessingStepType, string> = {
  DEPULPING: 'Pulping',
  SORTING: 'Sortir / rambang',
  WASHING: 'Cuci',
  SOAKING: 'Rendam',
  FERMENTATION: 'Fermentasi',
};

export const STATUS_LABELS: Record<ProcessingStatus, { label: string; color: string }> = {
  PLANNED: { label: 'Direncanakan', color: 'gray' },
  PROCESSING: { label: 'Diproses', color: 'blue' },
  DRYING: { label: 'Dijemur', color: 'yellow' },
  COMPLETED: { label: 'Selesai', color: 'green' },
  CANCELED: { label: 'Batal', color: 'red' },
};
