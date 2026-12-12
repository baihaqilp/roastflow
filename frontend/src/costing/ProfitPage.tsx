import { Badge, Card, Group, Stack, Tabs, Text, TextInput } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import type { ProductProfitReport, PurchaseProfit, SaleLineType } from '../api/types';
import { PageTitle } from '../components/PageTitle';
import { EmptyState, LoadingState, QueryError } from '../components/States';
import { monthRange, today } from '../dates';
import { COMMODITY_LABELS } from '../procurement/PurchasesPage';
import { rupiah } from '../sales/ProductsPage';

const LINE_TYPE_LABELS: Record<SaleLineType, { label: string; unit: string }> = {
  PACKAGED: { label: 'Kemasan', unit: 'pcs' },
  ROASTED_BULK: { label: 'Roasted curah', unit: 'kg' },
  GREEN_BEAN_BULK: { label: 'Green bean curah', unit: 'kg' },
};

// Said in words, not only in colour: a loss reads "Rugi", not a red number.
export function profitText(profit: number, marginPercent?: number | null): string {
  const amount = profit < 0 ? `Rugi ${rupiah.format(-profit)}` : `Laba ${rupiah.format(profit)}`;
  return marginPercent != null ? `${amount} (${marginPercent}%)` : amount;
}

export function ProfitPage() {
  return (
    <Stack>
      <PageTitle>Laba</PageTitle>
      <Tabs defaultValue="products" keepMounted={false}>
        <Tabs.List>
          <Tabs.Tab value="products">Per produk</Tabs.Tab>
          <Tabs.Tab value="purchases">Per purchase</Tabs.Tab>
        </Tabs.List>
        <Tabs.Panel value="products" pt="md">
          <ProductProfitPanel />
        </Tabs.Panel>
        <Tabs.Panel value="purchases" pt="md">
          <PurchaseProfitPanel />
        </Tabs.Panel>
      </Tabs>
      <Text size="sm" c="dimmed">
        Pendapatan dihitung setelah diskon dan tanpa ongkir; nota batal tidak dihitung. Modal dihitung dari data terbaru, jadi biaya yang
        diisi belakangan ikut mengubah laporan.
      </Text>
    </Stack>
  );
}

function ProductProfitPanel() {
  const thisMonth = today().slice(0, 7);
  const [month, setMonth] = useState(thisMonth);
  const { from, to } = month ? monthRange(month) : { from: '', to: '' };
  const report = useQuery({
    queryKey: ['costing', 'products', from, to],
    queryFn: () => api<ProductProfitReport>('GET', `/api/v1/costing/products?from=${from}&to=${to}`),
    enabled: month !== '',
  });
  const data = report.data;

  return (
    <Stack>
      <TextInput type="month" label="Bulan" value={month} max={thisMonth} onChange={(e) => setMonth(e.currentTarget.value)} />
      {report.isPending && month !== '' && <LoadingState label="Menghitung laba…" />}
      {report.error && <QueryError error={report.error} onRetry={() => void report.refetch()} />}
      {data && (
        <Card withBorder>
          <Stack gap={4}>
            <Text fw={700}>{profitText(data.profit ?? 0, data.marginPercent)}</Text>
            <Text size="sm">
              Pendapatan {rupiah.format(data.revenue ?? 0)} · modal {rupiah.format(data.cost ?? 0)}
            </Text>
          </Stack>
        </Card>
      )}
      {data?.rows?.length === 0 && <EmptyState>Belum ada penjualan pada bulan ini.</EmptyState>}
      {data?.rows?.map((row) => {
        const type = row.lineType ? LINE_TYPE_LABELS[row.lineType] : undefined;
        return (
          <Card key={`${row.lineType}:${row.sourceId}`} withBorder>
            <Stack gap={4}>
              <Group justify="space-between" wrap="nowrap">
                <Text fw={600}>{row.description}</Text>
                {type && <Badge variant="light">{type.label}</Badge>}
              </Group>
              <Text size="sm">
                Terjual {row.quantity} {type?.unit} · pendapatan {rupiah.format(row.revenue ?? 0)} · modal {rupiah.format(row.cost ?? 0)}
              </Text>
              <Text size="sm" fw={600}>
                {profitText(row.profit ?? 0, row.marginPercent)}
              </Text>
            </Stack>
          </Card>
        );
      })}
    </Stack>
  );
}

function PurchaseProfitPanel() {
  const purchases = useQuery({
    queryKey: ['costing', 'purchases'],
    queryFn: () => api<PurchaseProfit[]>('GET', '/api/v1/costing/purchases'),
  });

  return (
    <Stack>
      {purchases.isPending && <LoadingState label="Menghitung laba per purchase…" />}
      {purchases.error && <QueryError error={purchases.error} onRetry={() => void purchases.refetch()} />}
      {purchases.data?.length === 0 && <EmptyState>Belum ada purchase. Catat pembelian di menu Purchase.</EmptyState>}
      {purchases.data?.map((purchase) => (
        <Card key={purchase.purchaseId} withBorder component={Link} to={`/profit/purchases/${purchase.purchaseId}`}>
          <PurchaseProfitSummary purchase={purchase} />
        </Card>
      ))}
    </Stack>
  );
}

export function PurchaseProfitSummary({ purchase }: { purchase: PurchaseProfit }) {
  const sold = (purchase.revenue ?? 0) > 0 || (purchase.cost ?? 0) > 0;
  return (
    <Stack gap={4}>
      <Group justify="space-between" wrap="nowrap">
        <Text fw={600}>
          {purchase.purchaseDate} · {purchase.supplierName}
        </Text>
        {purchase.commodity && <Badge variant="light">{COMMODITY_LABELS[purchase.commodity]}</Badge>}
      </Group>
      <Text size="sm">
        Dibeli {purchase.totalWeightKg} kg seharga {rupiah.format(purchase.purchaseAmount ?? 0)}
      </Text>
      {sold ? (
        <>
          <Text size="sm">
            Terjual: pendapatan {rupiah.format(purchase.revenue ?? 0)} · modal {rupiah.format(purchase.cost ?? 0)}
          </Text>
          <Text size="sm" fw={600}>
            {profitText(purchase.profit ?? 0, purchase.marginPercent)}
          </Text>
        </>
      ) : (
        <Text size="sm" c="dimmed">
          Belum ada yang terjual dari purchase ini.
        </Text>
      )}
    </Stack>
  );
}
