import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import type { GreenBeanLot, Page, RoastingBatch, RoastingTrace, Weighing } from '../api/types';

export const roastingKeys = {
  all: ['roasting-batches'] as const,
  roastable: ['green-bean-lots', 'roastable'] as const,
};

// Filtered by the server, so lots with stock never fall off a client-side page limit.
export function useRoastableLots() {
  return useQuery({
    queryKey: roastingKeys.roastable,
    queryFn: () => api<Page<GreenBeanLot>>('GET', '/api/v1/green-bean-lots?grade=GOOD&status=AVAILABLE&page=0&size=100'),
  });
}

export function useRoastingBatches(page: number) {
  return useQuery({
    queryKey: [...roastingKeys.all, 'page', page],
    queryFn: () => api<Page<RoastingBatch>>('GET', `/api/v1/roasting-batches?page=${page}&size=20`),
  });
}

export function useRoastingTrace(id: string) {
  return useQuery({
    queryKey: [...roastingKeys.all, id, 'trace'],
    queryFn: () => api<RoastingTrace>('GET', `/api/v1/roasting-batches/${id}/traceability`),
  });
}

export function useRoastedWeighings(roastedLotId: string | undefined) {
  return useQuery({
    queryKey: ['roasted-coffee-lots', roastedLotId, 'weighings'],
    queryFn: () => api<Weighing[]>('GET', `/api/v1/roasted-coffee-lots/${roastedLotId}/weighings`),
    enabled: roastedLotId !== undefined,
  });
}
