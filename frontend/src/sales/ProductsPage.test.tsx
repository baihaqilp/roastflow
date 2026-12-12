import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { ProductsPage } from './ProductsPage';

const page = (content: unknown[]) => ({ content, page: 0, size: 100, totalElements: content.length, totalPages: 1 });

afterEach(() => vi.unstubAllGlobals());

function stubServer(extra?: (method: string, path: string, body: unknown) => Response | undefined) {
  const fetchMock = vi.fn(async (path: string, init?: RequestInit) => {
    const method = init?.method ?? 'GET';
    const body = init?.body ? JSON.parse(String(init.body)) : undefined;
    const handled = extra?.(method, path, body);
    if (handled) return handled;
    if (path.startsWith('/api/v1/products')) return jsonResponse(200, page([{ id: 'p1', name: 'Natural 250 g', netWeightG: 250, grind: 'BEAN', price: 85000, active: true }]));
    if (path.startsWith('/api/v1/green-bean-lots?grade=DEFECT'))
      return jsonResponse(200, page([{ id: 'd1', lotCode: 'GB-2026-0001-D1', grade: 'DEFECT', remainingWeightKg: 1.3 }]));
    if (path.startsWith('/api/v1/green-bean-lots')) return jsonResponse(200, page([{ id: 'g1', lotCode: 'GB-2026-0001-G1', grade: 'GOOD', remainingWeightKg: 4.2 }]));
    if (path.startsWith('/api/v1/roasting-batches'))
      return jsonResponse(200, page([
        { id: 'b1', batchCode: 'RB-2026-0001', roastedCoffeeLotId: 'r1', roastedRemainingWeightKg: 1.01 },
        { id: 'b2', batchCode: 'RB-2026-0002', roastedCoffeeLotId: 'r2', roastedRemainingWeightKg: 0 },
      ]));
    if (path.startsWith('/api/v1/bulk-prices')) return jsonResponse(200, page([{ lotType: 'ROASTED_COFFEE', lotId: 'r1', pricePerKg: 320000 }]));
    return jsonResponse(404, { message: 'not stubbed' });
  });
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

function render() {
  renderRoute([{ path: '/products', element: <ProductsPage /> }], '/products');
}

it('lists packaged products with weight, grind and price', async () => {
  stubServer();
  render();

  expect(await screen.findByText('Natural 250 g')).toBeInTheDocument();
  expect(screen.getByText(/250 g · Biji · Rp\s?85\.000/)).toBeInTheDocument();
});

it('creates a product from the form', async () => {
  const fetchMock = stubServer((method, path) =>
    method === 'POST' && path === '/api/v1/products' ? jsonResponse(201, { id: 'p2', name: 'Honey 100 g' }) : undefined,
  );
  render();

  await userEvent.click(await screen.findByRole('button', { name: 'Produk baru' }));
  await userEvent.type(screen.getByLabelText(/Nama produk/), 'Honey 100 g');
  await userEvent.type(screen.getByLabelText(/Berat bersih/), '100');
  await userEvent.click(screen.getByText('Bubuk'));
  await userEvent.type(screen.getByLabelText(/Harga per pcs/), '30000');
  await userEvent.click(screen.getByRole('button', { name: 'Simpan' }));

  await waitFor(() =>
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/products',
      expect.objectContaining({ method: 'POST', body: JSON.stringify({ grind: 'GROUND', name: 'Honey 100 g', netWeightG: 100, price: 30000 }) }),
    ),
  );
});

it('shows which sellable lots have a price and hides roasted lots that are empty', async () => {
  stubServer();
  render();

  await userEvent.click(await screen.findByRole('tab', { name: 'Harga curah per kg' }));

  expect(await screen.findByText('Roasted RB-2026-0001')).toBeInTheDocument();
  expect(screen.getByText(/Sisa 1.01 kg · Rp\s?320\.000 per kg/)).toBeInTheDocument();
  expect(screen.getByText(/Sisa 4.2 kg · belum ada harga/)).toBeInTheDocument();
  expect(screen.queryByText('Roasted RB-2026-0002')).not.toBeInTheDocument();
});

it('offers reject (DEFECT) lots for a price of their own, marked in words', async () => {
  stubServer();
  render();

  await userEvent.click(await screen.findByRole('tab', { name: 'Harga curah per kg' }));

  const reject = (await screen.findByText('Green bean reject GB-2026-0001-D1')).closest('.mantine-Card-root') as HTMLElement;
  expect(reject).toHaveTextContent('Reject');
  expect(reject).toHaveTextContent(/Sisa 1.3 kg · belum ada harga/);
  expect(screen.getByText('Green bean GB-2026-0001-G1').closest('.mantine-Card-root')).not.toHaveTextContent('Reject');
});
