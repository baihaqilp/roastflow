import { Alert, Badge, Card, Group, Loader, Pagination, Stack, Text, Title } from '@mantine/core';
import { useState } from 'react';
import { Link } from 'react-router';
import { ROAST_LEVEL_LABELS } from './labels';
import { useRoastingBatches } from './queries';

export function RoastingBatchesPage() {
  const [page, setPage] = useState(0);
  const batches = useRoastingBatches(page);

  return (
    <Stack>
      <Title order={3}>Roasting batch</Title>
      {batches.isPending && <Loader />}
      {batches.error && <Alert color="red">{batches.error.message}</Alert>}
      {batches.data?.content.length === 0 && <Text c="dimmed">Belum ada roasting.</Text>}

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
