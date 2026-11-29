import type { DispositionType, GreenBeanGrade } from '../api/types';

export const GRADE_LABELS: Record<GreenBeanGrade, { label: string; color: string }> = {
  UNSORTED: { label: 'Belum disortir', color: 'gray' },
  GOOD: { label: 'GOOD', color: 'green' },
  DEFECT: { label: 'DEFECT', color: 'orange' },
};

export const DISPOSITION_LABELS: Record<DispositionType, string> = {
  GIVEN_AWAY: 'Dibagikan',
  SOLD: 'Dijual',
};
