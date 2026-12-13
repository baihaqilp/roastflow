import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { PosPage } from './PosPage';

const sellable = {
  products: [{ productId: 'p1', name: 'Natural 250 g', netWeightG: 250, grind: 'BEAN', price: 85000, availablePcs: 2 }],
  lots: [
    { lotType: 'ROASTED_COFFEE', lotId: 'r1', lotCode: 'RB-2026-0001', pricePerKg: 320000, remainingKg: 1.5 },
    { lotType: 'GREEN_BEAN', lotId: 'd1', lotCode: 'GB-2026-0001-D1', grade: 'DEFECT', pricePerKg: 30000, remainingKg: 2 },
  ],
};

afterEach(() => vi.unstubAllGlobals());

function stubServer() {
  const fetchMock = vi.fn(async (_path: string, init?: RequestInit) =>
    init?.method === 'POST' ? jsonResponse(201, { id: 's1', code: 'INV-2026-00001' }) : jsonResponse(200, sellable),
  );
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

async function paste(input: HTMLElement, text: string) {
  await userEvent.click(input);
  await userEvent.paste(text);
}

function render() {
  renderRoute([{ path: '/pos', element: <PosPage /> }, { path: '/sales/:id', element: <p>nota</p> }], '/pos');
}

it('builds a cart from pieces and a weighed lot and shows the change', async () => {
  const fetchMock = stubServer();
  render();

  await userEvent.click(await screen.findByRole('button', { name: 'Tambah 1 Natural 250 g' }));
  await userEvent.click(screen.getByRole('button', { name: 'Tambah 1 Natural 250 g' }));
  await userEvent.click(screen.getAllByRole('button', { name: 'Timbang' })[0]!);
  await userEvent.type(screen.getByLabelText(/Berat \(kg\)/), '0.5');
  await userEvent.click(screen.getByRole('button', { name: 'Tambah ke keranjang' }));

  expect(screen.getByText(/Total Rp\s?330\.000/)).toBeInTheDocument();
  await userEvent.type(screen.getByLabelText(/Uang diterima/), '350000');
  expect(screen.getByText(/Kembalian Rp\s?20\.000/)).toBeInTheDocument();

  await userEvent.click(screen.getByRole('button', { name: 'Simpan & buat nota' }));
  await waitFor(() => expect(screen.getByText('nota')).toBeInTheDocument());
  const sent = JSON.parse(String(fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')?.[1]?.body));
  expect(sent).toMatchObject({
    paymentMethod: 'CASH',
    cashReceived: 350000,
    lines: [
      { lineType: 'PACKAGED', sourceId: 'p1', quantity: 2 },
      { lineType: 'ROASTED_BULK', sourceId: 'r1', quantity: 0.5 },
    ],
  });
});

it('will not save until the cash covers the total and a discount has a reason', async () => {
  stubServer();
  render();

  await userEvent.click(await screen.findByRole('button', { name: 'Tambah 1 Natural 250 g' }));
  await userEvent.type(screen.getByLabelText(/Uang diterima/), '50000');
  expect(screen.getByText('Uang diterima kurang dari total')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Simpan & buat nota' })).toBeDisabled();

  await userEvent.click(screen.getByText('QRIS'));
  await userEvent.type(screen.getByLabelText(/Diskon/), '5000');
  expect(screen.getByText('Isi alasan diskon')).toBeInTheDocument();
  await userEvent.type(screen.getByLabelText(/Alasan diskon/), 'Langganan');
  expect(screen.getByRole('button', { name: 'Simpan & buat nota' })).toBeEnabled();
  expect(screen.getByText(/Total Rp\s?80\.000/)).toBeInTheDocument();
});

it('never adds more pieces than are in stock', async () => {
  stubServer();
  render();

  for (let i = 0; i < 3; i++) await userEvent.click(await screen.findByRole('button', { name: 'Tambah 1 Natural 250 g' }));

  expect(screen.getByText(/2 pcs ×/)).toBeInTheDocument();
});

it('takes a WhatsApp order with the customer and shipping and no payment', async () => {
  const fetchMock = stubServer();
  render();

  await userEvent.click(await screen.findByText('Pesanan WA'));
  await userEvent.click(screen.getByRole('button', { name: 'Tambah 1 Natural 250 g' }));
  expect(screen.queryByLabelText(/Uang diterima/)).not.toBeInTheDocument();
  expect(screen.getByText('Isi nama dan nomor HP pemesan')).toBeInTheDocument();

  await userEvent.type(screen.getByLabelText(/Ongkir/), '15000');
  await userEvent.type(screen.getByLabelText(/Nama pemesan/), 'Bu Rina');
  await userEvent.type(screen.getByLabelText(/Nomor HP/), '0812-3456');
  expect(screen.getByText(/Total Rp\s?100\.000/)).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Simpan pesanan' }));

  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/v1/sales/orders', expect.objectContaining({ method: 'POST' })));
  const sent = JSON.parse(String(fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')?.[1]?.body));
  expect(sent).toMatchObject({ customerName: 'Bu Rina', customerPhone: '0812-3456', shippingFee: 15000 });
  expect(sent.paymentMethod).toBeUndefined();
});

it('puts a due date a week after the order and the buyer PO on the order for the invoice', async () => {
  const fetchMock = stubServer();
  render();

  await userEvent.click(await screen.findByText('Pesanan WA'));
  await userEvent.click(screen.getByRole('button', { name: 'Tambah 1 Natural 250 g' }));
  // Pasted rather than typed key by key: this test fills five fields and must stay fast on a busy CI runner.
  await paste(screen.getByLabelText(/Nama pemesan/), 'Kopi Sabin');
  await paste(screen.getByLabelText(/Nomor HP/), '0812-3456');
  const orderDate = screen.getByLabelText(/Tanggal pesan/);
  await userEvent.clear(orderDate);
  await paste(orderDate, '2026-11-20');
  expect(screen.getByLabelText(/Jatuh tempo/)).toHaveValue('2026-11-27');
  await paste(screen.getByLabelText(/No. PO/), 'WA/2026/11/20/01');
  await userEvent.click(screen.getByRole('button', { name: 'Simpan pesanan' }));

  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/v1/sales/orders', expect.objectContaining({ method: 'POST' })));
  const sent = JSON.parse(String(fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')?.[1]?.body));
  expect(sent).toMatchObject({ saleDate: '2026-11-20', dueDate: '2026-11-27', purchaseOrderRef: 'WA/2026/11/20/01' });
});

it('sells reject green bean at its own price and calls it reject in the cart', async () => {
  const fetchMock = stubServer();
  render();

  expect(await screen.findByText('Green bean reject GB-2026-0001-D1')).toBeInTheDocument();
  await userEvent.click(screen.getAllByRole('button', { name: 'Timbang' })[1]!);
  await userEvent.type(screen.getByLabelText(/Berat \(kg\)/), '1.5');
  await userEvent.click(screen.getByRole('button', { name: 'Tambah ke keranjang' }));

  expect(screen.getAllByText(/Green bean reject GB-2026-0001-D1/)).toHaveLength(2);
  expect(screen.getByText(/Total Rp\s?45\.000/)).toBeInTheDocument();
  await userEvent.type(screen.getByLabelText(/Uang diterima/), '45000');
  await userEvent.click(screen.getByRole('button', { name: 'Simpan & buat nota' }));
  await waitFor(() => expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(true));
  const sent = JSON.parse(String(fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')?.[1]?.body));
  expect(sent.lines).toEqual([{ lineType: 'GREEN_BEAN_BULK', sourceId: 'd1', quantity: 1.5 }]);
});
