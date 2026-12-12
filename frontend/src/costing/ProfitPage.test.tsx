import { fireEvent, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { ProfitPage } from './ProfitPage';
import { PurchaseProfitPage } from './PurchaseProfitPage';

afterEach(() => vi.unstubAllGlobals());

const purchase = {
  purchaseId: 'p1',
  purchaseDate: '2026-09-25',
  supplierName: 'Pak Budi',
  commodity: 'GREEN_BEAN',
  totalWeightKg: 10,
  purchaseAmount: 1200000,
  revenue: 170000,
  cost: 110750,
  profit: 59250,
  marginPercent: 34.85,
};

it('asks for the whole chosen month and says a loss in words', async () => {
  const fetchMock = vi.fn(async () =>
    jsonResponse(200, {
      revenue: 100000,
      cost: 120000,
      profit: -20000,
      marginPercent: -20,
      rows: [{ lineType: 'PACKAGED', sourceId: 'x', description: 'Natural 250 g', quantity: 2, revenue: 100000, cost: 120000, profit: -20000, marginPercent: -20 }],
    }),
  );
  vi.stubGlobal('fetch', fetchMock);
  renderRoute([{ path: '/profit', element: <ProfitPage /> }], '/profit');

  fireEvent.change(screen.getByLabelText('Bulan'), { target: { value: '2026-02' } });

  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/v1/costing/products?from=2026-02-01&to=2026-02-28', expect.anything()));
  expect(await screen.findByText('Natural 250 g')).toBeInTheDocument();
  expect(screen.getAllByText(/Rugi Rp\s?20\.000 \(-20%\)/)).toHaveLength(2);
  expect(screen.getByText(/Terjual 2 pcs/)).toBeInTheDocument();
});

it('lists purchases with what they earned and links each to its cost breakdown', async () => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) =>
      path.startsWith('/api/v1/costing/purchases')
        ? jsonResponse(200, [purchase, { ...purchase, purchaseId: 'p2', supplierName: 'Bu Sri', revenue: 0, cost: 0, profit: 0, marginPercent: null }])
        : jsonResponse(200, { rows: [], revenue: 0, cost: 0, profit: 0 }),
    ),
  );
  renderRoute([{ path: '/profit', element: <ProfitPage /> }], '/profit');

  await userEvent.click(screen.getByRole('tab', { name: 'Per purchase' }));

  expect(await screen.findByText(/Laba Rp\s?59\.250 \(34\.85%\)/)).toBeInTheDocument();
  expect(screen.getByText('Belum ada yang terjual dari purchase ini.')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: /Pak Budi/ })).toHaveAttribute('href', '/profit/purchases/p1');
});

it('shows the cost per unit of every stage, indented under its parent', async () => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () =>
      jsonResponse(200, {
        purchase,
        stages: [
          { stage: 'GREEN_BEAN_LOT', id: 'g', code: 'GB-1', detail: 'UNSORTED', depth: 0, quantity: 10, costPerUnit: 120000 },
          { stage: 'GREEN_BEAN_LOT', id: 'd', code: 'GB-1-D1', detail: 'DEFECT', depth: 1, quantity: 2, costPerUnit: 0 },
          { stage: 'ROASTED_LOT', id: 'r', code: 'RB-1', depth: 2, quantity: 1, addedCost: 20000, costPerUnit: 207500 },
          { stage: 'PACKAGING_RUN', id: 'k', code: 'PK-1', detail: 'Natural 250 g', depth: 3, quantity: 4, addedCost: 3500, costPerUnit: 55375 },
          { stage: 'PROCESSING_BATCH', id: 'b', code: 'PB-1', detail: 'DRYING', depth: 1, addedCost: 0 },
        ],
      }),
    ),
  );
  renderRoute([{ path: '/profit/purchases/:id', element: <PurchaseProfitPage /> }], '/profit/purchases/p1');

  expect(await screen.findByText('Green bean GB-1-D1 · DEFECT')).toBeInTheDocument();
  expect(screen.getByText(/1 kg · biaya Rp\s?20\.000 · modal Rp\s?207\.500\/kg/)).toBeInTheDocument();
  expect(screen.getByText(/4 pcs · kemasan Rp\s?3\.500\/pcs · modal Rp\s?55\.375\/pcs/)).toBeInTheDocument();
  expect(screen.getByText('belum ada hasil')).toBeInTheDocument();
  expect(screen.getByText('Kemasan PK-1 · Natural 250 g').closest('li')).toHaveStyle({ paddingLeft: '36px' });
});
