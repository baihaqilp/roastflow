import { screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import { setSession } from '../auth/session';
import { jsonResponse, renderRoute } from '../test/render';
import { InvoicePage } from './InvoicePage';

const order = {
  id: 's1',
  code: 'RHK/INV/2026/0001',
  channel: 'ORDER',
  status: 'RESERVED',
  saleDate: '2026-11-20',
  dueDate: '2026-11-27',
  purchaseOrderRef: 'WA/2026/11/20/01',
  customerName: 'Kopi Sabin',
  customerPhone: '0812-3456',
  lines: [{ lineNo: 1, lineType: 'GREEN_BEAN_BULK', description: 'Green bean GB-2026-0001-G1', quantity: 4, unitPrice: 180000, lineAmount: 720000 }],
  subtotal: 720000,
  discount: 0,
  shippingFee: 0,
  total: 720000,
};

const profile = {
  businessName: 'Rehas Kopi',
  address: 'Wanayasa, Banjarnegara',
  phone: '0822-1234',
  bankName: 'Blu by BCA Digital',
  bankAccountNumber: '0013 1646 0622',
  bankAccountHolder: 'Pemilik',
  invoiceNotes: 'Klaim timbangan maksimal 3 hari\nCantumkan nomor invoice saat transfer',
};

function token(role: string): string {
  const body = btoa(JSON.stringify({ sub: 'u1', username: 'u', roles: [role] }));
  return `x.${body}.y`;
}

function serve(sale: object, seller: object) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => jsonResponse(200, path.includes('business-profile') ? seller : sale)),
  );
}

function render() {
  renderRoute([{ path: '/sales/:id/invoice', element: <InvoicePage /> }], '/sales/s1/invoice');
}

afterEach(() => {
  vi.unstubAllGlobals();
  setSession(null);
});

it('prints the letterhead, the buyer, due date, PO, bank and notes of an unpaid order', async () => {
  setSession(token('CASHIER'));
  serve(order, profile);
  render();

  expect(await screen.findByRole('heading', { name: 'INVOICE' })).toBeInTheDocument();
  expect(screen.getByText('Rehas Kopi')).toBeInTheDocument();
  expect(screen.getByText('Kopi Sabin')).toBeInTheDocument();
  expect(screen.getByText('27/11/2026')).toBeInTheDocument();
  expect(screen.getByText('WA/2026/11/20/01')).toBeInTheDocument();
  expect(screen.getByText('4 kg')).toBeInTheDocument();
  expect(screen.getByText('No. rekening: 0013 1646 0622')).toBeInTheDocument();
  expect(screen.getByText('• Cantumkan nomor invoice saat transfer')).toBeInTheDocument();
  expect(screen.getAllByText(/Rp\s?720\.000/).length).toBeGreaterThan(0);
  expect(screen.getByRole('button', { name: 'Cetak / Simpan PDF' })).toBeInTheDocument();
});

it('marks a paid order as settled so the buyer can keep it as proof', async () => {
  setSession(token('CASHIER'));
  serve({ ...order, status: 'PAID', paymentMethod: 'TRANSFER' }, profile);
  render();

  expect(await screen.findByRole('heading', { name: 'INVOICE — LUNAS' })).toBeInTheDocument();
  expect(screen.getByText('Lunas · Transfer')).toBeInTheDocument();
});

it('warns the owner with a link when the business profile is empty', async () => {
  setSession(token('OWNER'));
  serve(order, {});
  render();

  expect(await screen.findByText('Data usaha belum diisi')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Isi data usaha' })).toHaveAttribute('href', '/business-profile');
});

it('offers no print for a canceled order', async () => {
  setSession(token('CASHIER'));
  serve({ ...order, status: 'CANCELED', canceledDate: '2026-11-21', cancellationReason: 'Batal' }, profile);
  render();

  expect(await screen.findByText('Pesanan dibatalkan')).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: 'Cetak / Simpan PDF' })).not.toBeInTheDocument();
});
