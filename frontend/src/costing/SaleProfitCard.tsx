import { Card, Group, Stack, Text } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import type { SaleCosting } from '../api/types';
import { hasAnyRole, useSession } from '../auth/useSession';
import { QueryError } from '../components/States';
import { rupiah } from '../sales/ProductsPage';

// Shown to the owner only; the cashier never requests it, and the server refuses it to anyone else (ADR-033).
export function SaleProfitCard({ saleId }: { saleId: string }) {
  const session = useSession();
  if (!hasAnyRole(session, 'OWNER')) return null;
  return <OwnerSaleProfit saleId={saleId} />;
}

function OwnerSaleProfit({ saleId }: { saleId: string }) {
  const costing = useQuery({ queryKey: ['costing', 'sale', saleId], queryFn: () => api<SaleCosting>('GET', `/api/v1/costing/sales/${saleId}`) });
  if (costing.error) return <QueryError error={costing.error} onRetry={() => void costing.refetch()} />;
  if (!costing.data) return null;
  const data = costing.data;
  return (
    <Card withBorder className="no-print">
      <Stack gap={4}>
        <Text fw={600}>Modal & laba (hanya Pemilik)</Text>
        {data.lines?.map((line) => (
          <Group key={line.lineNo} justify="space-between" wrap="nowrap">
            <Text size="sm">{line.description}</Text>
            <Text size="sm">
              modal {rupiah.format(line.cost ?? 0)} · laba {rupiah.format(line.profit ?? 0)}
            </Text>
          </Group>
        ))}
        <Group justify="space-between">
          <Text fw={700}>Laba</Text>
          <Text fw={700}>
            {rupiah.format(data.profit ?? 0)}
            {data.marginPercent != null ? ` (${data.marginPercent}%)` : ''}
          </Text>
        </Group>
        <Text size="sm" c="dimmed">
          Pendapatan {rupiah.format(data.revenue ?? 0)} setelah diskon, tanpa ongkir; modal {rupiah.format(data.cost ?? 0)}. Dihitung dari data terbaru.
        </Text>
      </Stack>
    </Card>
  );
}
