import type { ProcessingStatus, ProcessingStepType } from '../api/types';

export type BatchAction =
  | { kind: 'start' }
  | { kind: 'recordStep'; stepType: ProcessingStepType }
  | { kind: 'startDrying' }
  | { kind: 'complete' }
  | { kind: 'cancel' };

// Mirrors the server lifecycle (ADR-014, ADR-015) only to decide which buttons to show; the server still rejects anything else.
export function nextActions(
  status: ProcessingStatus,
  recordedSteps: ProcessingStepType[],
  stepsBeforeDrying: ProcessingStepType[],
): BatchAction[] {
  switch (status) {
    case 'PLANNED':
      return [{ kind: 'start' }, { kind: 'cancel' }];
    case 'PROCESSING': {
      // Steps are recorded strictly in plan order, so the next one is at the index of the recorded count.
      const next = stepsBeforeDrying[recordedSteps.length];
      return [next ? { kind: 'recordStep', stepType: next } : { kind: 'startDrying' }, { kind: 'cancel' }];
    }
    case 'DRYING':
      return [{ kind: 'complete' }];
    case 'COMPLETED':
    case 'CANCELED':
      return [];
  }
}
