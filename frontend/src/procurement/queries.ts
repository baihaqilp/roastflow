import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import type { CoffeeVariety, Farm, Page, Purchase, Supplier } from '../api/types';

export const procurementKeys = {
  suppliers: ['suppliers'] as const,
  farms: ['farms'] as const,
  varieties: ['coffee-varieties'] as const,
  purchases: ['purchases'] as const,
};

function pageOf<T>(path: string, page: number, size = 20) {
  return api<Page<T>>('GET', `${path}?page=${page}&size=${size}`);
}

export const useSuppliers = (page = 0, size = 20) =>
  useQuery({ queryKey: [...procurementKeys.suppliers, page, size], queryFn: () => pageOf<Supplier>('/api/v1/suppliers', page, size) });
export const useFarms = (page = 0, size = 20) =>
  useQuery({ queryKey: [...procurementKeys.farms, page, size], queryFn: () => pageOf<Farm>('/api/v1/farms', page, size) });
export const useVarieties = (page = 0, size = 20) =>
  useQuery({ queryKey: [...procurementKeys.varieties, page, size], queryFn: () => pageOf<CoffeeVariety>('/api/v1/coffee-varieties', page, size) });
export const usePurchases = (page = 0) =>
  useQuery({ queryKey: [...procurementKeys.purchases, page], queryFn: () => pageOf<Purchase>('/api/v1/purchases', page) });
