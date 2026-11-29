import { Badge, Card, Group, Pagination, Stack, Text } from '@mantine/core';
import { useState } from 'react';
import { Link } from 'react-router';
import { ROAST_LEVEL_LABELS } from './labels';
import { useRoastingBatches } from './queries';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError, EmptyState } from '../components/States';

export function RoastingBatchesPage() {
  const [page, setPage] = useState(0);
  const batches = useRoastingBatches(page);

  return (
    <Stack>
      <PageTitle>Roasting batch</PageTitle>
      {batches.isPending && <LoadingState label="Memuat batch…" />}
      {batches.error && <QueryError error={batches.error} onRetry={() => void batches.refetch()} />}
      {batches.data?.content.length === 0 && <EmptyState>Belum ada roasting. Mulai dari halaman Siap roasting.</EmptyState>}

      {batches.data?.content.map((batch) => (
        <Card key={batch.id} withBorder component={Link} to={`/roasting-batches/${batch.id}`}>
          <Group justify="space-between" wrap="nowrap">
            <Stack gap={2}>
              <Text fw={600}>{batch.batchCode}</Text>
              <Text size="sm" c="dimmed">
                {batch.roastDate} · {batch.inputWeightKg} → {batch.outputWeightKg} kg · susut {batch.roastLossPercent}%
              </Text>
            </Stack>
            {batch.roastLevel && <Badge variant="light">{ROAST_LEVEL_LABELS[batch.roastLevel]}</Badge>}
          </Group>
        </Card>
      ))}

      {batches.data && batches.data.totalPages > 1 && (
        <Pagination total={batches.data.totalPages} value={page + 1} onChange={(value) => setPage(value - 1)} />
      )}
    </Stack>
  );
}
