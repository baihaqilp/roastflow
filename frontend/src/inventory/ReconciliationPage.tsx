import { Badge, Button, Card, Group, Stack, Table, Text } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import type { LotMismatch, Reconciliation } from '../api/types';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError } from '../components/States';
import { ScrollTable } from '../components/ScrollTable';

const LOT_TYPE_LABELS: Record<NonNullable<LotMismatch['lotType']>, string> = {
  CHERRY: 'Cherry',
  GREEN_BEAN: 'Green bean',
  ROASTED_COFFEE: 'Roasted coffee',
  PACKAGED_COFFEE: 'Kemasan',
};

export function ReconciliationPage() {
  const report = useQuery({
    queryKey: ['inventory', 'reconciliation'],
    queryFn: () => api<Reconciliation>('GET', '/api/v1/inventory/reconciliation'),
  });

  return (
    <Stack>
      <Group justify="space-between">
        <PageTitle>Rekonsiliasi stok</PageTitle>
        <Button variant="light" onClick={() => void report.refetch()} loading={report.isFetching}>
          Periksa ulang
        </Button>
      </Group>
      <Text size="sm" c="dimmed">
        Saldo ledger tiap lot (masuk − keluar) dibandingkan dengan sisa stok lot. Selisih hanya dilaporkan, tidak dikoreksi otomatis.
      </Text>

      {report.isPending && <LoadingState label="Memeriksa ledger dan stok…" />}
      {report.error && <QueryError error={report.error} onRetry={() => void report.refetch()} />}
      {report.data && (
        <>
          <Card withBorder>
            <Group>
              <Text>{report.data.checkedLots} lot diperiksa</Text>
              {report.data.mismatchCount === 0 ? (
                <Badge color="green">Semua cocok</Badge>
              ) : (
                <Badge color="red">{report.data.mismatchCount} selisih</Badge>
              )}
            </Group>
          </Card>
          {(report.data.mismatches?.length ?? 0) > 0 && (
            <ScrollTable label="Selisih per lot" minWidth={520}>
              <Table striped>
                <Table.Thead>
                  <Table.Tr>
                    <Table.Th>Lot</Table.Th>
                    <Table.Th>Jenis</Table.Th>
                    <Table.Th>Stok (kg)</Table.Th>
                    <Table.Th>Ledger (kg)</Table.Th>
                    <Table.Th>Selisih (kg)</Table.Th>
                  </Table.Tr>
                </Table.Thead>
                <Table.Tbody>
                  {report.data.mismatches?.map((m) => (
                    <Table.Tr key={m.lotId}>
                      {/* A lot code is missing when the ledger points at a lot that no longer exists. */}
                      <Table.Td>{m.lotCode ?? `(tanpa lot) ${m.lotId?.slice(0, 8)}`}</Table.Td>
                      <Table.Td>{m.lotType && LOT_TYPE_LABELS[m.lotType]}</Table.Td>
                      <Table.Td>{m.stockRemainingKg ?? '—'}</Table.Td>
                      <Table.Td>{m.ledgerBalanceKg ?? '—'}</Table.Td>
                      <Table.Td c="red">{m.differenceKg}</Table.Td>
                    </Table.Tr>
                  ))}
                </Table.Tbody>
              </Table>
            </ScrollTable>
          )}
        </>
      )}
    </Stack>
  );
}
