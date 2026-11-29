import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import type { CherryLot, Page, ProcessingBatch, ProcessingMethodInfo, ProcessingStep } from '../api/types';

export const processingKeys = {
  all: ['processing-batches'] as const,
  page: (page: number) => ['processing-batches', 'page', page] as const,
  detail: (id: string) => ['processing-batches', id] as const,
  steps: (id: string) => ['processing-batches', id, 'steps'] as const,
};

export function useProcessingBatches(page: number) {
  return useQuery({
    queryKey: processingKeys.page(page),
    queryFn: () => api<Page<ProcessingBatch>>('GET', `/api/v1/processing-batches?page=${page}&size=20`),
  });
}

export function useProcessingBatch(id: string) {
  return useQuery({ queryKey: processingKeys.detail(id), queryFn: () => api<ProcessingBatch>('GET', `/api/v1/processing-batches/${id}`) });
}

export function useProcessingSteps(id: string) {
  return useQuery({ queryKey: processingKeys.steps(id), queryFn: () => api<ProcessingStep[]>('GET', `/api/v1/processing-batches/${id}/steps`) });
}

// Method rules only change with a deploy, so they are fetched once per page load.
export function useProcessingMethods() {
  return useQuery({
    queryKey: ['processing-methods'],
    queryFn: () => api<ProcessingMethodInfo[]>('GET', '/api/v1/processing-batches/methods'),
    staleTime: Infinity,
  });
}

export function useAvailableCherryLots() {
  return useQuery({
    queryKey: ['cherry-lots', 'available'],
    queryFn: async () =>
      (await api<Page<CherryLot>>('GET', '/api/v1/cherry-lots?page=0&size=100')).content.filter((lot) => lot.status === 'AVAILABLE'),
  });
}
