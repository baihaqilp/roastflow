import { Alert, Badge, Button, Card, Divider, Group, Modal, Stack, Text, TextInput, Textarea } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useParams } from 'react-router';
import { api, errorMessage } from '../api/client';
import type { PaySaleRequest, PaymentMethod, Sale } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { hasAnyRole, useSession } from '../auth/useSession';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError } from '../components/States';
import { dayMonthYear, today } from '../dates';
import { PAYMENT_LABELS, SALE_STATUS_LABELS } from './cart';
import { changeCentsOf, PaymentFields } from './PaymentFields';
import { sellableKey } from './PosPage';
import { rupiah } from './ProductsPage';
import { SaleProfitCard } from '../costing/SaleProfitCard';

function quantityText(line: NonNullable<Sale['lines']>[number]): string {
  return line.lineType === 'PACKAGED' ? `${line.quantity} pcs` : `${line.quantity} kg`;
}

// Plain text for WhatsApp or the share sheet; the printed page shows the same lines.
export function receiptText(sale: Sale): string {
  const rows = (sale.lines ?? []).map((line) => `${line.description} ${quantityText(line)} × ${rupiah.format(line.unitPrice ?? 0)} = ${rupiah.format(line.lineAmount ?? 0)}`);
  const discount = (sale.discount ?? 0) > 0 ? [`Diskon −${rupiah.format(sale.discount ?? 0)} (${sale.discountReason})`] : [];
  const shipping = (sale.shippingFee ?? 0) > 0 ? [`Ongkir ${rupiah.format(sale.shippingFee ?? 0)}`] : [];
  const paid = sale.paymentMethod ? PAYMENT_LABELS[sale.paymentMethod] : 'belum dibayar';
  return [`Nota ${sale.code} · ${sale.saleDate}`, ...rows, ...discount, ...shipping, `Total ${rupiah.format(sale.total ?? 0)} (${paid})`].join('\n');
}

export const STATUS_COLORS: Record<NonNullable<Sale['status']>, string> = { RESERVED: 'yellow', PAID: 'blue', COMPLETED: 'green', CANCELED: 'red' };

// Only the step the server would accept next is offered, like the processing batch screen.
function nextOrderAction(sale: Sale): 'pay' | 'complete' | null {
  if (sale.channel !== 'ORDER') return null;
  if (sale.status === 'RESERVED') return 'pay';
  if (sale.status === 'PAID') return 'complete';
  return null;
}

export function SaleReceiptPage() {
  const { id = '' } = useParams();
  const session = useSession();
  const narrow = useMediaQuery('(max-width: 600px)');
  const [canceling, setCanceling] = useState(false);
  const [paying, setPaying] = useState(false);
  const complete = useApiMutation(() => api<Sale>('POST', `/api/v1/sales/${id}/complete`), {
    invalidate: [['sales']],
    success: (done) => `Pesanan ${done.code} selesai`,
  });
  const sale = useQuery({ queryKey: ['sales', id], queryFn: () => api<Sale>('GET', `/api/v1/sales/${id}`) });

  if (sale.isPending) return <LoadingState label="Memuat nota…" />;
  if (sale.error) return <QueryError error={sale.error} onRetry={() => void sale.refetch()} />;
  const data = sale.data;

  async function share() {
    const text = receiptText(data);
    if (navigator.share) {
      await navigator.share({ title: `Nota ${data.code}`, text }).catch(() => undefined);
    } else {
      window.open(`https://wa.me/?text=${encodeURIComponent(text)}`, '_blank', 'noopener');
    }
  }

  return (
    <Stack>
      <Group justify="space-between">
        <PageTitle>{`Nota ${data.code ?? ''}`}</PageTitle>
        {data.status && <Badge color={STATUS_COLORS[data.status]}>{SALE_STATUS_LABELS[data.status]}</Badge>}
      </Group>
      {data.status === 'CANCELED' && (
        <Alert color="red" title="Transaksi dibatalkan">
          {data.canceledDate} · {data.cancellationReason}. Stok sudah dikembalikan.
        </Alert>
      )}
      <Card withBorder>
        <Stack gap="xs">
          <Text size="sm" c="dimmed">
            {data.saleDate}
          </Text>
          {data.channel === 'ORDER' && (
            <Stack gap={0}>
              <Text size="sm" fw={600}>
                {data.customerName} · {data.customerPhone}
              </Text>
              {data.customerAddress && <Text size="sm">{data.customerAddress}</Text>}
              {data.dueDate && <Text size="sm">Jatuh tempo {dayMonthYear(data.dueDate)}</Text>}
              {data.purchaseOrderRef && <Text size="sm">No. PO {data.purchaseOrderRef}</Text>}
            </Stack>
          )}
          {data.lines?.map((line) => (
            <Group key={line.lineNo} justify="space-between" wrap="nowrap" align="flex-start">
              <Stack gap={0}>
                <Text size="sm" fw={600}>
                  {line.description}
                </Text>
                <Text size="sm" c="dimmed">
                  {quantityText(line)} × {rupiah.format(line.unitPrice ?? 0)}
                </Text>
              </Stack>
              <Text size="sm">{rupiah.format(line.lineAmount ?? 0)}</Text>
            </Group>
          ))}
          <Divider />
          <Group justify="space-between">
            <Text size="sm">Subtotal</Text>
            <Text size="sm">{rupiah.format(data.subtotal ?? 0)}</Text>
          </Group>
          {(data.discount ?? 0) > 0 && (
            <Group justify="space-between">
              <Text size="sm">Diskon ({data.discountReason})</Text>
              <Text size="sm">−{rupiah.format(data.discount ?? 0)}</Text>
            </Group>
          )}
          {(data.shippingFee ?? 0) > 0 && (
            <Group justify="space-between">
              <Text size="sm">Ongkir</Text>
              <Text size="sm">{rupiah.format(data.shippingFee ?? 0)}</Text>
            </Group>
          )}
          <Group justify="space-between">
            <Text fw={700}>Total</Text>
            <Text fw={700}>{rupiah.format(data.total ?? 0)}</Text>
          </Group>
          {data.paymentMethod && (
            <Text size="sm">
              {PAYMENT_LABELS[data.paymentMethod]}
              {data.paymentMethod === 'CASH' && ` · diterima ${rupiah.format(data.cashReceived ?? 0)} · kembalian ${rupiah.format(data.changeDue ?? 0)}`}
            </Text>
          )}
        </Stack>
      </Card>
      <SaleProfitCard saleId={id} />
      {complete.error && <Alert color="red">{errorMessage(complete.error)}</Alert>}
      <Group className="no-print">
        {nextOrderAction(data) === 'pay' && <Button onClick={() => setPaying(true)}>Tandai dibayar</Button>}
        {nextOrderAction(data) === 'complete' && (
          <Button onClick={() => complete.mutate(undefined)} loading={complete.isPending}>
            Tandai selesai
          </Button>
        )}
        <Button variant={nextOrderAction(data) ? 'light' : 'filled'} onClick={() => window.print()}>
          Cetak
        </Button>
        {data.channel === 'ORDER' && data.status !== 'CANCELED' && (
          <Button component={Link} to={`/sales/${id}/invoice`} variant="light">
            Invoice
          </Button>
        )}
        <Button variant="light" onClick={() => void share()}>
          Bagikan
        </Button>
        <Button component={Link} to="/pos" variant="light">
          Transaksi baru
        </Button>
        {hasAnyRole(session, 'OWNER') && data.status !== 'CANCELED' && (
          <Button variant="light" color="red" onClick={() => setCanceling(true)}>
            Batalkan
          </Button>
        )}
      </Group>
      <Modal opened={paying} onClose={() => setPaying(false)} title={`Pembayaran ${data.code}`} fullScreen={narrow}>
        <PayForm sale={data} onDone={() => setPaying(false)} />
      </Modal>
      <Modal opened={canceling} onClose={() => setCanceling(false)} title={`Batalkan ${data.code}`} fullScreen={narrow}>
        <CancelForm sale={data} onDone={() => setCanceling(false)} />
      </Modal>
    </Stack>
  );
}

function CancelForm({ sale, onDone }: { sale: Sale; onDone: () => void }) {
  const [form, setForm] = useState({ canceledDate: today(), reason: '' });
  const cancel = useApiMutation((request: typeof form) => api<Sale>('POST', `/api/v1/sales/${sale.id}/cancel`, request), {
    invalidate: [['sales'], sellableKey],
    success: (canceled) => `${canceled.code} dibatalkan; stok dikembalikan`,
    onSuccess: onDone,
  });
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        cancel.mutate(form);
      }}
    >
      <Stack>
        {cancel.error && <Alert color="red">{errorMessage(cancel.error)}</Alert>}
        <Text size="sm">Transaksi tetap tersimpan dengan tanda batal; semua barangnya kembali ke stok asal.</Text>
        <TextInput type="date" label="Tanggal batal" value={form.canceledDate} min={sale.saleDate} max={today()} onChange={(e) => setForm({ ...form, canceledDate: e.currentTarget.value })} required />
        <Textarea label="Alasan" maxLength={500} value={form.reason} onChange={(e) => setForm({ ...form, reason: e.currentTarget.value })} required />
        <Button type="submit" color="red.9" loading={cancel.isPending}>
          Batalkan transaksi
        </Button>
      </Stack>
    </form>
  );
}

function PayForm({ sale, onDone }: { sale: Sale; onDone: () => void }) {
  const [payment, setPayment] = useState<PaymentMethod>('TRANSFER');
  const [cash, setCash] = useState<number | undefined>();
  const totalCents = Math.round((sale.total ?? 0) * 100);
  const change = changeCentsOf(cash, totalCents);
  const short = payment === 'CASH' && (change === null || change < 0);
  const pay = useApiMutation((request: PaySaleRequest) => api<Sale>('POST', `/api/v1/sales/${sale.id}/pay`, request), {
    invalidate: [['sales']],
    success: (paid) => `Pesanan ${paid.code} dibayar`,
    onSuccess: onDone,
  });
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        pay.mutate({ paymentMethod: payment, cashReceived: payment === 'CASH' ? cash : undefined });
      }}
    >
      <Stack>
        {pay.error && <Alert color="red">{errorMessage(pay.error)}</Alert>}
        <Text fw={700}>Total {rupiah.format(sale.total ?? 0)}</Text>
        <PaymentFields payment={payment} onPayment={setPayment} onCash={setCash} changeCents={change} />
        <Button type="submit" disabled={short} loading={pay.isPending}>
          Simpan pembayaran
        </Button>
      </Stack>
    </form>
  );
}
