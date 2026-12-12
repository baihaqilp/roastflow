import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { ReactElement } from 'react';
import { afterEach, expect, it, vi } from 'vitest';
import { setSession } from '../auth/session';
import { jsonResponse, renderRoute } from '../test/render';
import { CostEntriesCard } from './CostEntriesCard';
import { SaleProfitCard } from './SaleProfitCard';

// Unsigned test tokens: the page only reads the role claim, the server checks the signature.
function token(role: string): string {
  return `x.${btoa(JSON.stringify({ sub: 'u1', username: 'u', roles: [role] }))}.y`;
}

afterEach(() => {
  vi.unstubAllGlobals();
  setSession(null);
});

function render(element: ReactElement) {
  renderRoute([{ path: '/', element }], '/');
}

it('lets the owner add a batch cost and shows the running total', async () => {
  const fetchMock = vi.fn(async (_path: string, init?: RequestInit) =>
    init?.method === 'POST'
      ? jsonResponse(201, { id: 'e2', category: 'ENERGY', amount: 15000 })
      : jsonResponse(200, [{ id: 'e1', category: 'LABOR', amount: 50000, notes: 'Dua orang' }]),
  );
  vi.stubGlobal('fetch', fetchMock);
  setSession(token('OWNER'));
  render(<CostEntriesCard targetType="ROASTING_BATCH" targetId="b1" />);

  expect(await screen.findByText('Dua orang')).toBeInTheDocument();
  expect(screen.getByText(/Total Rp\s?50\.000/)).toBeInTheDocument();
  await userEvent.type(screen.getByLabelText(/Jumlah/), '15000');
  await userEvent.click(screen.getByRole('button', { name: 'Tambah biaya' }));

  await waitFor(() =>
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/costing/entries',
      expect.objectContaining({ method: 'POST', body: JSON.stringify({ targetType: 'ROASTING_BATCH', targetId: 'b1', category: 'LABOR', amount: 15000 }) }),
    ),
  );
});

it('shows operators nothing and never asks the server for costs', () => {
  const fetchMock = vi.fn();
  vi.stubGlobal('fetch', fetchMock);
  setSession(token('ROASTING_OPERATOR'));
  render(<CostEntriesCard targetType="ROASTING_BATCH" targetId="b1" />);

  expect(screen.queryByText('Biaya batch')).not.toBeInTheDocument();
  expect(fetchMock).not.toHaveBeenCalled();
});

it('shows the owner the profit of a receipt but hides it from the cashier', async () => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () =>
      jsonResponse(200, {
        saleId: 's1',
        lines: [{ lineNo: 1, description: 'Natural 250 g', cost: 108250, profit: 61750 }],
        revenue: 170000,
        cost: 108250,
        profit: 61750,
        marginPercent: 36.32,
      }),
    ),
  );
  setSession(token('OWNER'));
  render(<SaleProfitCard saleId="s1" />);

  expect(await screen.findByText(/Rp\s?61\.750 \(36\.32%\)/)).toBeInTheDocument();
});

it('renders nothing on a receipt for the cashier', () => {
  const fetchMock = vi.fn();
  vi.stubGlobal('fetch', fetchMock);
  setSession(token('CASHIER'));
  render(<SaleProfitCard saleId="s1" />);

  expect(screen.queryByText(/Modal & laba/)).not.toBeInTheDocument();
  expect(fetchMock).not.toHaveBeenCalled();
});
