import { Alert, Badge, Button, Card, Divider, Group, Modal, Stack, Text, TextInput, Textarea } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useParams } from 'react-router';
import { api, errorMessage } from '../api/client';
import type { Sale } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { hasAnyRole, useSession } from '../auth/useSession';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError } from '../components/States';
import { today } from '../dates';
import { PAYMENT_LABELS, SALE_STATUS_LABELS } from './cart';
import { sellableKey } from './PosPage';
import { rupiah } from './ProductsPage';

function quantityText(line: NonNullable<Sale['lines']>[number]): string {
  return line.lineType === 'PACKAGED' ? `${line.quantity} pcs` : `${line.quantity} kg`;
}

// Plain text for WhatsApp or the share sheet; the printed page shows the same lines.
export function receiptText(sale: Sale): string {
  const rows = (sale.lines ?? []).map((line) => `${line.description} ${quantityText(line)} × ${rupiah.format(line.unitPrice ?? 0)} = ${rupiah.format(line.lineAmount ?? 0)}`);
  const discount = (sale.discount ?? 0) > 0 ? [`Diskon −${rupiah.format(sale.discount ?? 0)} (${sale.discountReason})`] : [];
  return [`Nota ${sale.code} · ${sale.saleDate}`, ...rows, ...discount, `Total ${rupiah.format(sale.total ?? 0)} (${sale.paymentMethod ? PAYMENT_LABELS[sale.paymentMethod] : ''})`].join('\n');
}

export function SaleReceiptPage() {
  const { id = '' } = useParams();
  const session = useSession();
  const narrow = useMediaQuery('(max-width: 600px)');
  const [canceling, setCanceling] = useState(false);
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
        {data.status && <Badge color={data.status === 'CANCELED' ? 'red' : 'green'}>{SALE_STATUS_LABELS[data.status]}</Badge>}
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
      <Group className="no-print">
        <Button onClick={() => window.print()}>Cetak</Button>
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
