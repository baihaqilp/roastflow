import { Badge, Card, Group, Pagination, SegmentedControl, Stack, Text } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import type { Page, SaleListItem, SaleStatus } from '../api/types';
import { PageTitle } from '../components/PageTitle';
import { EmptyState, LoadingState, QueryError } from '../components/States';
import { SALE_STATUS_LABELS } from './cart';
import { rupiah } from './ProductsPage';
import { STATUS_COLORS } from './SaleReceiptPage';

const EMPTY: Record<SaleStatus, string> = {
  RESERVED: 'Tidak ada pesanan yang menunggu pembayaran.',
  PAID: 'Tidak ada pesanan dibayar yang belum dikirim.',
  COMPLETED: 'Belum ada pesanan selesai.',
  CANCELED: 'Belum ada pesanan dibatalkan.',
};

export function OrdersPage() {
  const [status, setStatus] = useState<SaleStatus>('RESERVED');
  const [page, setPage] = useState(1);
  const orders = useQuery({
    queryKey: ['sales', 'orders', status, page],
    queryFn: () => api<Page<SaleListItem>>('GET', `/api/v1/sales?channel=ORDER&status=${status}&page=${page - 1}&size=20`),
  });

  return (
    <Stack>
      <PageTitle>Pesanan</PageTitle>
      <SegmentedControl
        aria-label="Status pesanan"
        value={status}
        onChange={(value) => {
          setStatus(value as SaleStatus);
          setPage(1);
        }}
        data={(Object.keys(SALE_STATUS_LABELS) as SaleStatus[]).map((value) => ({ value, label: SALE_STATUS_LABELS[value] }))}
      />
      {orders.isPending && <LoadingState label="Memuat pesanan…" />}
      {orders.error && <QueryError error={orders.error} onRetry={() => void orders.refetch()} />}
      {orders.data?.content.length === 0 && <EmptyState>{EMPTY[status]}</EmptyState>}
      {orders.data?.content.map((order) => (
        <Card key={order.id} withBorder component={Link} to={`/sales/${order.id}`}>
          <Group justify="space-between" wrap="nowrap">
            <Stack gap={0}>
              <Text fw={600}>{order.customerName}</Text>
              <Text size="sm" c="dimmed">
                {order.code} · {order.saleDate}
              </Text>
            </Stack>
            <Group gap="xs" wrap="nowrap">
              {order.status && <Badge color={STATUS_COLORS[order.status]}>{SALE_STATUS_LABELS[order.status]}</Badge>}
              <Text fw={600}>{rupiah.format(order.total ?? 0)}</Text>
            </Group>
          </Group>
        </Card>
      ))}
      {(orders.data?.totalPages ?? 0) > 1 && <Pagination total={orders.data?.totalPages ?? 1} value={page} onChange={setPage} aria-label="Halaman pesanan" />}
    </Stack>
  );
}
