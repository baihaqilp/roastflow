import { Badge, Card, Group, Pagination, SegmentedControl, Stack, Text } from '@mantine/core';
import { useState } from 'react';
import { Link } from 'react-router';
import type { GreenBeanGrade, GreenBeanLotStatus } from '../api/types';
import { METHOD_LABELS } from '../processing/labels';
import { GRADE_LABELS } from './labels';
import { useGreenBeanLots } from './queries';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError, EmptyState } from '../components/States';

export function GreenBeanLotsPage() {
  const [page, setPage] = useState(0);
  const [grade, setGrade] = useState<GreenBeanGrade | null>(null);
  const [status, setStatus] = useState<GreenBeanLotStatus | null>('AVAILABLE');
  const lots = useGreenBeanLots(page, grade, status);

  return (
    <Stack>
      <PageTitle>Green bean</PageTitle>
      <Group>
        <SegmentedControl
          size="xs"
          data={[{ value: '', label: 'Semua' }, ...Object.entries(GRADE_LABELS).map(([value, g]) => ({ value, label: g.label }))]}
          value={grade ?? ''}
          onChange={(value) => {
            setGrade((value as GreenBeanGrade) || null);
            setPage(0);
          }}
        />
        <SegmentedControl
          size="xs"
          data={[
            { value: 'AVAILABLE', label: 'Ada stok' },
            { value: 'DEPLETED', label: 'Habis' },
            { value: '', label: 'Semua' },
          ]}
          value={status ?? ''}
          onChange={(value) => {
            setStatus((value as GreenBeanLotStatus) || null);
            setPage(0);
          }}
        />
      </Group>

      {lots.isPending && <LoadingState label="Memuat lot…" />}
      {lots.error && <QueryError error={lots.error} onRetry={() => void lots.refetch()} />}
      {lots.data?.content.length === 0 && <EmptyState>Tidak ada lot untuk filter ini. Ubah filter di atas.</EmptyState>}

      {lots.data?.content.map((lot) => (
        <Card key={lot.id} withBorder component={Link} to={`/green-bean-lots/${lot.id}`}>
          <Group justify="space-between" wrap="nowrap">
            <Stack gap={2}>
              <Text fw={600}>{lot.lotCode}</Text>
              <Text size="sm" c="dimmed">
                {lot.processingMethod && METHOD_LABELS[lot.processingMethod]} · {lot.remainingWeightKg} / {lot.initialWeightKg} kg · resting s.d. {lot.restingEndDate}
              </Text>
            </Stack>
            {lot.grade && <Badge color={GRADE_LABELS[lot.grade].color}>{GRADE_LABELS[lot.grade].label}</Badge>}
          </Group>
        </Card>
      ))}

      {lots.data && lots.data.totalPages > 1 && <Pagination total={lots.data.totalPages} value={page + 1} onChange={(v) => setPage(v - 1)} />}
    </Stack>
  );
}
