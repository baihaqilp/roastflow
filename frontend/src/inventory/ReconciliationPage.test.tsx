import { screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { ReconciliationPage } from './ReconciliationPage';

afterEach(() => vi.unstubAllGlobals());

it('lists each mismatch, including ledger rows whose lot no longer exists', async () => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () =>
      jsonResponse(200, {
        checkedLots: 12,
        mismatchCount: 2,
        mismatches: [
          { lotId: 'aaaa1111-0000', lotType: 'CHERRY', lotCode: 'CH-OLD', stockRemainingKg: 10, ledgerBalanceKg: 0, differenceKg: 10 },
          { lotId: 'bbbb2222-0000', lotType: 'GREEN_BEAN', ledgerBalanceKg: 3, differenceKg: -3 },
        ],
      }),
    ),
  );
  renderRoute([{ path: '/reconciliation', element: <ReconciliationPage /> }], '/reconciliation');

  expect(await screen.findByText('2 selisih')).toBeInTheDocument();
  expect(screen.getByText('CH-OLD')).toBeInTheDocument();
  expect(screen.getByText('(tanpa lot) bbbb2222')).toBeInTheDocument();
});
