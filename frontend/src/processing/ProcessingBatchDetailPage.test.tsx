import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { today } from '../dates';
import { jsonResponse, renderRoute } from '../test/render';
import { ProcessingBatchDetailPage } from './ProcessingBatchDetailPage';

const batch = { id: 'b1', batchCode: 'PB-2026-001', processingMethod: 'WASHED', status: 'PROCESSING', inputWeightKg: 25, startDate: '2026-11-20' };
const methods = [{ method: 'WASHED', stepsBeforeDrying: ['DEPULPING', 'SORTING', 'WASHING', 'SOAKING'] }];

beforeEach(() => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: string) => {
      if (input.endsWith('/methods')) return jsonResponse(200, methods);
      if (input.endsWith('/steps')) return jsonResponse(200, [{ stepType: 'DEPULPING', startDate: '2026-11-20' }]);
      return jsonResponse(200, batch);
    }),
  );
});

afterEach(() => vi.unstubAllGlobals());

it('shows only the next step of the method and opens it with today as a visible date', async () => {
  renderRoute([{ path: '/processing-batches/:id', element: <ProcessingBatchDetailPage /> }], '/processing-batches/b1');

  const next = await screen.findByRole('button', { name: 'Catat sortir / rambang' });
  expect(screen.getByRole('button', { name: 'Batalkan' })).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Mulai jemur' })).not.toBeInTheDocument();
  expect(screen.queryByRole('button', { name: /Catat cuci/ })).not.toBeInTheDocument();

  await userEvent.click(next);

  expect(await screen.findByLabelText(/Tanggal mulai/)).toHaveValue(today());
});
