import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import type { GreenBeanDisposition, GreenBeanGrade, GreenBeanLot, GreenBeanLotStatus, GreenBeanSorting, Page, Weighing } from '../api/types';

export const greenBeanKeys = { all: ['green-bean-lots'] as const };

export function useGreenBeanLots(page: number, grade: GreenBeanGrade | null, status: GreenBeanLotStatus | null) {
  const params = new URLSearchParams({ page: String(page), size: '20' });
  if (grade) params.set('grade', grade);
  if (status) params.set('status', status);
  return useQuery({
    queryKey: [...greenBeanKeys.all, 'list', page, grade, status],
    queryFn: () => api<Page<GreenBeanLot>>('GET', `/api/v1/green-bean-lots?${params}`),
  });
}

export function useGreenBeanLot(id: string) {
  return useQuery({ queryKey: [...greenBeanKeys.all, id], queryFn: () => api<GreenBeanLot>('GET', `/api/v1/green-bean-lots/${id}`) });
}

export function useSortings(id: string) {
  return useQuery({ queryKey: [...greenBeanKeys.all, id, 'sortings'], queryFn: () => api<GreenBeanSorting[]>('GET', `/api/v1/green-bean-lots/${id}/sortings`) });
}

export function useGreenBeanWeighings(id: string) {
  return useQuery({ queryKey: [...greenBeanKeys.all, id, 'weighings'], queryFn: () => api<Weighing[]>('GET', `/api/v1/green-bean-lots/${id}/weighings`) });
}

// Owner only on the server: disposition notes may name the buyer and the price.
export function useDispositions(id: string, enabled: boolean) {
  return useQuery({
    queryKey: [...greenBeanKeys.all, id, 'dispositions'],
    queryFn: () => api<GreenBeanDisposition[]>('GET', `/api/v1/green-bean-lots/${id}/dispositions`),
    enabled,
  });
}
