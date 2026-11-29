import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { OrdersPage } from './OrdersPage';

afterEach(() => vi.unstubAllGlobals());

it('lists orders by status, starting with those waiting for payment', async () => {
  const fetchMock = vi.fn(async (path: string) =>
    jsonResponse(200, {
      content: path.includes('status=RESERVED') ? [{ id: 's1', code: 'INV-2026-00007', customerName: 'Bu Rina', saleDate: '2026-11-25', status: 'RESERVED', total: 185000 }] : [],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    }),
  );
  vi.stubGlobal('fetch', fetchMock);
  renderRoute([{ path: '/orders', element: <OrdersPage /> }], '/orders');

  expect(await screen.findByText('Bu Rina')).toBeInTheDocument();
  expect(fetchMock).toHaveBeenCalledWith('/api/v1/sales?channel=ORDER&status=RESERVED&page=0&size=20', expect.anything());

  await userEvent.click(screen.getByText('Dibayar'));
  await waitFor(() => expect(screen.getByText('Tidak ada pesanan dibayar yang belum dikirim.')).toBeInTheDocument());
});
