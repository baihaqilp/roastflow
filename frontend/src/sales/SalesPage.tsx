import { Badge, Card, Group, Pagination, SimpleGrid, Stack, Text, TextInput } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import type { Page, PaymentMethod, SaleListItem, SaleSummary } from '../api/types';
import { hasAnyRole, useSession } from '../auth/useSession';
import { PageTitle } from '../components/PageTitle';
import { EmptyState, LoadingState, QueryError } from '../components/States';
import { today } from '../dates';
import { PAYMENT_LABELS, SALE_STATUS_LABELS } from './cart';
import { rupiah } from './ProductsPage';
import { STATUS_COLORS } from './SaleReceiptPage';

export function SalesPage() {
  const session = useSession();
  const owner = hasAnyRole(session, 'OWNER');
  const [date, setDate] = useState(today());
  const [page, setPage] = useState(1);
  const sales = useQuery({
    queryKey: ['sales', 'list', date, page],
    queryFn: () => api<Page<SaleListItem>>('GET', `/api/v1/sales?date=${date}&page=${page - 1}&size=20`),
    enabled: date !== '',
  });
  const summary = useQuery({
    queryKey: ['sales', 'summary', date],
    queryFn: () => api<SaleSummary>('GET', `/api/v1/sales/summary?from=${date}&to=${date}`),
    enabled: owner && date !== '',
  });
  const byMethod = summary.data?.days?.[0]?.totalByMethod ?? {};

  return (
    <Stack>
      <PageTitle>Penjualan</PageTitle>
      <TextInput
        type="date"
        label="Tanggal"
        value={date}
        max={today()}
        onChange={(e) => {
          setDate(e.currentTarget.value);
          setPage(1);
        }}
      />
      {owner && summary.data && (
        <Card withBorder>
          <Stack gap={4}>
            <Text fw={700}>
              Total {rupiah.format(summary.data.total ?? 0)} · {summary.data.saleCount} transaksi
            </Text>
            <SimpleGrid cols={3}>
              {(Object.keys(PAYMENT_LABELS) as PaymentMethod[]).map((method) => (
                <Text key={method} size="sm">
                  {PAYMENT_LABELS[method]} {rupiah.format(byMethod[method] ?? 0)}
                </Text>
              ))}
            </SimpleGrid>
            <Text size="sm" c="dimmed">
              Transaksi batal tidak dihitung.
            </Text>
          </Stack>
        </Card>
      )}
      {sales.isPending && <LoadingState label="Memuat penjualan…" />}
      {sales.error && <QueryError error={sales.error} onRetry={() => void sales.refetch()} />}
      {sales.data?.content.length === 0 && <EmptyState>Belum ada penjualan pada tanggal ini.</EmptyState>}
      {sales.data?.content.map((sale) => (
        <Card key={sale.id} withBorder component={Link} to={`/sales/${sale.id}`}>
          <Group justify="space-between" wrap="nowrap">
            <Stack gap={0}>
              <Text fw={600}>
                {sale.code}
                {sale.customerName ? ` · ${sale.customerName}` : ''}
              </Text>
              <Text size="sm" c="dimmed">
                {sale.paymentMethod ? PAYMENT_LABELS[sale.paymentMethod] : 'Belum dibayar'}
              </Text>
            </Stack>
            <Group gap="xs" wrap="nowrap">
              {sale.status && <Badge color={STATUS_COLORS[sale.status]}>{SALE_STATUS_LABELS[sale.status]}</Badge>}
              <Text fw={600}>{rupiah.format(sale.total ?? 0)}</Text>
            </Group>
          </Group>
        </Card>
      ))}
      {(sales.data?.totalPages ?? 0) > 1 && <Pagination total={sales.data?.totalPages ?? 1} value={page} onChange={setPage} aria-label="Halaman penjualan" />}
    </Stack>
  );
}
