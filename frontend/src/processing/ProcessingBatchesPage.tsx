import { Alert, Badge, Button, Card, Group, Modal, Pagination, Select, Stack, Text, TextInput } from '@mantine/core';
import { useDisclosure, useMediaQuery } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { api, errorMessage } from '../api/client';
import { WeightInput } from '../components/WeightInput';
import type { CreateProcessingBatchRequest, ProcessingBatch, ProcessingMethod } from '../api/types';
import { today } from '../dates';
import { METHOD_LABELS, STATUS_LABELS } from './labels';
import { processingKeys, useAvailableCherryLots, useProcessingBatches } from './queries';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError, EmptyState } from '../components/States';

export function ProcessingBatchesPage() {
  const [page, setPage] = useState(0);
  const [creating, { open, close }] = useDisclosure();
  const batches = useProcessingBatches(page);
  const narrow = useMediaQuery('(max-width: 600px)');

  return (
    <Stack>
      <Group justify="space-between">
        <PageTitle>Processing batch</PageTitle>
        <Button onClick={open}>Batch baru</Button>
      </Group>

      {batches.isPending && <LoadingState label="Memuat batch…" />}
      {batches.error && <QueryError error={batches.error} onRetry={() => void batches.refetch()} />}
      {batches.data?.content.length === 0 && <EmptyState>Belum ada batch. Buat batch pertama dengan tombol Batch baru.</EmptyState>}

      {batches.data?.content.map((batch) => <BatchCard key={batch.id} batch={batch} />)}

      {batches.data && batches.data.totalPages > 1 && (
        <Pagination total={batches.data.totalPages} value={page + 1} onChange={(value) => setPage(value - 1)} />
      )}

      <Modal opened={creating} onClose={close} title="Batch baru" fullScreen={narrow}>
        <CreateBatchForm onDone={close} />
      </Modal>
    </Stack>
  );
}

function BatchCard({ batch }: { batch: ProcessingBatch }) {
  const status = batch.status ? STATUS_LABELS[batch.status] : undefined;
  return (
    <Card withBorder component={Link} to={`/processing-batches/${batch.id}`}>
      <Group justify="space-between" wrap="nowrap">
        <Stack gap={2}>
          <Text fw={600}>{batch.batchCode}</Text>
          <Text size="sm" c="dimmed">
            {batch.processingMethod && METHOD_LABELS[batch.processingMethod]} · {batch.inputWeightKg} kg · mulai {batch.startDate}
          </Text>
        </Stack>
        {status && <Badge color={status.color}>{status.label}</Badge>}
      </Group>
    </Card>
  );
}

function CreateBatchForm({ onDone }: { onDone: () => void }) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const cherryLots = useAvailableCherryLots();
  const [form, setForm] = useState<Partial<CreateProcessingBatchRequest>>({ startDate: today() });

  const create = useMutation({
    mutationFn: (request: CreateProcessingBatchRequest) => api<ProcessingBatch>('POST', '/api/v1/processing-batches', request),
    onSuccess: (batch) => {
      void queryClient.invalidateQueries({ queryKey: processingKeys.all });
      void queryClient.invalidateQueries({ queryKey: ['cherry-lots'] });
      notifications.show({ color: 'green', message: `Batch ${batch.batchCode} dibuat` });
      onDone();
      navigate(`/processing-batches/${batch.id}`);
    },
  });

  const selectedLot = cherryLots.data?.find((lot) => lot.id === form.cherryLotId);

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    create.mutate(form as CreateProcessingBatchRequest);
  }

  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
        <Select
          label="Cherry lot"
          placeholder={cherryLots.isPending ? 'Memuat…' : 'Pilih lot'}
          data={(cherryLots.data ?? []).map((lot) => ({ value: lot.id ?? '', label: `${lot.lotCode} · sisa ${lot.remainingWeightKg} kg` }))}
          value={form.cherryLotId ?? null}
          onChange={(value) => setForm({ ...form, cherryLotId: value ?? undefined })}
          searchable
          required
        />
        <TextInput
          label="Kode batch"
          description="Kosongkan untuk dibuat otomatis"
          value={form.batchCode ?? ''}
          onChange={(e) => setForm({ ...form, batchCode: e.currentTarget.value })}
          maxLength={50}
        />
        <Select
          label="Metode"
          data={Object.entries(METHOD_LABELS).map(([value, label]) => ({ value, label }))}
          value={form.processingMethod ?? null}
          onChange={(value) => setForm({ ...form, processingMethod: (value as ProcessingMethod) ?? undefined })}
          required
        />
        <WeightInput
          label="Berat cherry masuk (kg)"
          description={selectedLot ? `Sisa lot ${selectedLot.remainingWeightKg} kg` : undefined}
          min={0.001}
          max={selectedLot?.remainingWeightKg}
          onChange={(kg) => setForm({ ...form, inputWeightKg: kg })}
          required
        />
        <TextInput
          type="date"
          label="Tanggal mulai"
          value={form.startDate ?? ''}
          onChange={(e) => setForm({ ...form, startDate: e.currentTarget.value })}
          required
        />
        <Button type="submit" loading={create.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}
