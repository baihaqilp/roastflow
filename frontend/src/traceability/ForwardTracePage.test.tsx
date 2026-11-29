import { screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { PurchaseTracePage } from './ForwardTracePage';

afterEach(() => vi.unstubAllGlobals());

const trace = {
  purchase: { id: 'p1', supplierName: 'Pak Budi', purchaseDate: '2026-09-01', farmName: 'Kebun Budi', varietyName: 'Sigarar Utang', totalWeightKg: 30 },
  cherryLots: [
    {
      id: 'c1',
      lotCode: 'CH-1',
      initialWeightKg: 30,
      remainingWeightKg: 0,
      processingBatches: [
        {
          id: 'b1',
          batchCode: 'PB-1',
          processingMethod: 'NATURAL',
          status: 'COMPLETED',
          inputWeightKg: 25,
          startDate: '2026-09-01',
          greenBeanLot: {
            id: 'g1',
            lotCode: 'GB-1',
            grade: 'UNSORTED',
            initialWeightKg: 5,
            remainingWeightKg: 0,
            dispositions: [],
            roastingBatches: [],
            sortings: [
              {
                id: 's1',
                sortedDate: '2026-10-12',
                inputWeightKg: 5,
                goodWeightKg: 4.2,
                defectWeightKg: 0.6,
                unaccountedWeightKg: 0.2,
                goodLot: { id: 'g2', lotCode: 'GB-G', grade: 'GOOD', sortings: [], dispositions: [], roastingBatches: [{ id: 'r1', batchCode: 'RB-1', roastDate: '2026-10-14', roastLevel: 'MEDIUM', inputWeightKg: 1.25, outputWeightKg: 1.01 }] },
                defectLot: { id: 'g3', lotCode: 'GB-D', grade: 'DEFECT', sortings: [], roastingBatches: [], dispositions: [{ id: 'd1', dispositionType: 'SOLD', dispositionDate: '2026-10-13', weightKg: 0.6 }] },
              },
            ],
          },
        },
        { id: 'b2', batchCode: 'PB-2', processingMethod: 'WASHED', status: 'PLANNED', inputWeightKg: 5, startDate: '2026-09-03' },
      ],
    },
  ],
  greenBeanLots: [],
  summary: { greenBeanIntoStockKg: 5, roastingBatchCount: 1, roastedOutputKg: 1.01, roastingBatchCodes: ['RB-1'] },
};

it('draws the purchase down to each roast and disposition, and marks unfinished batches', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => jsonResponse(200, trace)));
  renderRoute([{ path: '/traceability/purchases/:id', element: <PurchaseTracePage /> }], '/traceability/purchases/p1');

  expect(await screen.findByText('Roasting RB-1')).toHaveAttribute('href', '/roasting-batches/r1');
  expect(screen.getByText('Dijual')).toBeInTheDocument();
  expect(screen.getByText('Lot GB-G')).toHaveAttribute('href', '/green-bean-lots/g2');
  expect(screen.getByText('Belum menjadi green bean')).toBeInTheDocument();
  expect(screen.getByText('1.01 kg')).toBeInTheDocument();
});
