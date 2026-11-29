import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { PackagingPage } from './PackagingPage';

const page = (content: unknown[]) => ({ content, page: 0, size: 20, totalElements: content.length, totalPages: 1 });

afterEach(() => vi.unstubAllGlobals());

function stubServer() {
  const fetchMock = vi.fn(async (path: string, init?: RequestInit) => {
    if (init?.method === 'POST') return jsonResponse(201, { id: 'k2', code: 'PK-2026-0002', pcs: 8, productName: 'Natural 250 g', packagingLossKg: 0.08 });
    if (path === '/api/v1/packaging-runs/products') return jsonResponse(200, [{ id: 'p1', name: 'Natural 250 g', netWeightG: 250, grind: 'BEAN' }]);
    if (path.startsWith('/api/v1/roasting-batches'))
      return jsonResponse(200, page([{ batchCode: 'RB-2026-0001', roastedCoffeeLotId: 'r1', roastedRemainingWeightKg: 2.4, roastDate: '2026-01-01' }]));
    return jsonResponse(200, page([{ id: 'k1', code: 'PK-2026-0001', productName: 'Natural 250 g', grind: 'BEAN', pcs: 8, remainingPcs: 5, packedDate: '2026-10-21', roastingBatchCode: 'RB-2026-0001', roastedUsedKg: 2.08, packagingLossKg: 0.08 }]));
  });
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

function render() {
  renderRoute([{ path: '/packaging-runs', element: <PackagingPage /> }], '/packaging-runs');
}

it('lists runs with remaining pieces, source roast and loss', async () => {
  stubServer();
  render();

  expect(await screen.findByText('PK-2026-0001')).toBeInTheDocument();
  expect(screen.getByText('sisa 5 / 8 pcs')).toBeInTheDocument();
  expect(screen.getByText(/dari RB-2026-0001 · diambil 2.08 kg, susut 0.08 kg/)).toBeInTheDocument();
});

async function fillForm(usedKg: string) {
  await userEvent.click(await screen.findByRole('button', { name: 'Kemas' }));
  await userEvent.click(screen.getByRole('combobox', { name: /^Roasted coffee/ }));
  await userEvent.click(await screen.findByRole('option', { name: /RB-2026-0001/ }));
  await userEvent.click(screen.getByRole('combobox', { name: /^Produk/ }));
  await userEvent.click(await screen.findByRole('option', { name: /Natural 250 g/ }));
  await userEvent.type(screen.getByLabelText(/Jumlah/), '8');
  await userEvent.type(screen.getByLabelText(/diambil dari lot/), usedKg);
}

it('previews the loss and sends the packaging run', async () => {
  const fetchMock = stubServer();
  render();

  await fillForm('2.08');
  expect(screen.getByText('Perkiraan susut kemasan 0.08 kg')).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Simpan' }));

  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/v1/packaging-runs', expect.objectContaining({ method: 'POST' })));
  const sent = JSON.parse(String(fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')?.[1]?.body));
  expect(sent).toMatchObject({ roastedCoffeeLotId: 'r1', productId: 'p1', pcs: 8, roastedUsedKg: 2.08 });
});

it('blocks saving when less than the net weight is taken from the lot', async () => {
  stubServer();
  render();

  await fillForm('1.9');

  expect(screen.getByText('Kurang 0.1 kg dari berat bersih')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Simpan' })).toBeDisabled();
});
