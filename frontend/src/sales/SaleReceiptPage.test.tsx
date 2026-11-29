import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { setSession } from '../auth/session';
import { jsonResponse, renderRoute } from '../test/render';
import { receiptText, SaleReceiptPage } from './SaleReceiptPage';

const sale = {
  id: 's1',
  code: 'INV-2026-00001',
  status: 'COMPLETED',
  saleDate: '2026-11-01',
  lines: [{ lineNo: 1, lineType: 'PACKAGED', description: 'Natural 250 g', quantity: 2, unitPrice: 85000, lineAmount: 170000 }],
  subtotal: 170000,
  discount: 10000,
  discountReason: 'Langganan',
  total: 160000,
  paymentMethod: 'CASH',
  cashReceived: 200000,
  changeDue: 40000,
};

// Unsigned test tokens: the page only reads the role claim, the server checks the signature.
function token(role: string): string {
  const body = btoa(JSON.stringify({ sub: 'u1', username: 'u', roles: [role] }));
  return `x.${body}.y`;
}

beforeEach(() => vi.stubGlobal('fetch', vi.fn(async () => jsonResponse(200, sale))));
afterEach(() => {
  vi.unstubAllGlobals();
  setSession(null);
});

function render() {
  renderRoute([{ path: '/sales/:id', element: <SaleReceiptPage /> }], '/sales/s1');
}

it('shows the receipt with discount, cash and change', async () => {
  setSession(token('CASHIER'));
  render();

  expect(await screen.findByRole('heading', { name: 'Nota INV-2026-00001' })).toBeInTheDocument();
  expect(screen.getByText('Diskon (Langganan)')).toBeInTheDocument();
  expect(screen.getByText(/Tunai · diterima Rp\s?200\.000 · kembalian Rp\s?40\.000/)).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Batalkan' })).not.toBeInTheDocument();
});

it('lets only the owner cancel', async () => {
  setSession(token('OWNER'));
  render();

  expect(await screen.findByRole('button', { name: 'Batalkan' })).toBeInTheDocument();
});

it('offers only the next step of an order and records the payment', async () => {
  const order = { ...sale, channel: 'ORDER', status: 'RESERVED', paymentMethod: undefined, cashReceived: undefined, changeDue: undefined,
    customerName: 'Bu Rina', customerPhone: '0812-3456', customerAddress: 'Jl. Melati 3', shippingFee: 15000 };
  const fetchMock = vi.fn(async (_path: string, init?: RequestInit) =>
    init?.method === 'POST' ? jsonResponse(200, { ...order, status: 'PAID', paymentMethod: 'TRANSFER' }) : jsonResponse(200, order),
  );
  vi.stubGlobal('fetch', fetchMock);
  setSession(token('CASHIER'));
  render();

  expect(await screen.findByText('Bu Rina · 0812-3456')).toBeInTheDocument();
  expect(screen.getByText('Ongkir')).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Tandai selesai' })).not.toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Tandai dibayar' }));
  await userEvent.click(screen.getByRole('button', { name: 'Simpan pembayaran' }));

  await waitFor(() =>
    expect(fetchMock).toHaveBeenCalledWith('/api/v1/sales/s1/pay', expect.objectContaining({ body: JSON.stringify({ paymentMethod: 'TRANSFER' }) })),
  );
});

it('writes the same receipt as plain text for sharing', () => {
  expect(receiptText(sale as never)).toMatch(/^Nota INV-2026-00001 · 2026-11-01\nNatural 250 g 2 pcs × Rp\s?85\.000 = Rp\s?170\.000\nDiskon −Rp\s?10\.000 \(Langganan\)\nTotal Rp\s?160\.000 \(Tunai\)$/);
});
