import { screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { PurchasesPage } from './PurchasesPage';

afterEach(() => vi.unstubAllGlobals());

it('offers the allocation that matches the purchase commodity', async () => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () =>
      jsonResponse(200, {
        content: [
          { id: 'p1', supplierName: 'Pak Budi', commodity: 'CHERRY', totalWeightKg: 30, pricePerKg: 35000, totalAmount: 1050000 },
          { id: 'p2', supplierName: 'Bu Sari', commodity: 'GREEN_BEAN', totalWeightKg: 10, pricePerKg: 120000, totalAmount: 1200000 },
        ],
        page: 0,
        size: 20,
        totalElements: 2,
        totalPages: 1,
      }),
    ),
  );
  renderRoute([{ path: '/purchases', element: <PurchasesPage /> }], '/purchases');

  expect(await screen.findByRole('button', { name: 'Buat cherry lot' })).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Buat lot green bean' })).toBeInTheDocument();
  expect(screen.getByText(/1\.050\.000/)).toBeInTheDocument();
});
