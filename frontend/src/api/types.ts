import type { components } from './schema';

type Schemas = components['schemas'];

// Written by GlobalExceptionHandler, so it is not part of any controller signature in the generated spec.
export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
}
export type TokenResponse = Schemas['TokenResponse'];
export type ProcessingBatch = Schemas['ProcessingBatchResponse'];
export type ProcessingStep = Schemas['ProcessingStepResponse'];
export type ProcessingMethodInfo = Schemas['ProcessingMethodResponse'];
export type ProcessingStepType = NonNullable<ProcessingStep['stepType']>;
export type ProcessingStatus = NonNullable<ProcessingBatch['status']>;

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type CherryLot = Schemas['CherryLotResponse'];
export type ProcessingMethod = NonNullable<ProcessingBatch['processingMethod']>;
export type CreateProcessingBatchRequest = Schemas['CreateProcessingBatchRequest'];
export type RecordProcessingStepRequest = Schemas['RecordProcessingStepRequest'];
export type StartDryingRequest = Schemas['StartDryingRequest'];
export type CompleteProcessingBatchRequest = Schemas['CompleteProcessingBatchRequest'];
export type CancelProcessingBatchRequest = Schemas['CancelProcessingBatchRequest'];

export type GreenBeanLot = Schemas['GreenBeanLotResponse'];
export type RoastingBatch = Schemas['RoastingBatchResponse'];
export type RoastingTrace = Schemas['RoastingTraceabilityResponse'];
export type RoastLevel = NonNullable<RoastingBatch['roastLevel']>;
export type CreateRoastingBatchRequest = Schemas['CreateRoastingBatchRequest'];
export type Weighing = Schemas['WeighingResponse'];
export type RecordWeighingRequest = Schemas['RecordWeighingRequest'];
export type AdjustmentReason = RecordWeighingRequest['reason'];
