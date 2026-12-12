import { Alert, Anchor, Badge, Button, Card, Group, Modal, Select, SimpleGrid, Stack, Table, Text, TextInput, Textarea } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router';
import { api, errorMessage } from '../api/client';
import { Field } from '../components/Field';
import { WeightInput } from '../components/WeightInput';
import type { AdjustmentReason, RecordWeighingRequest, RoastingBatch, RoastingTrace } from '../api/types';
import { today } from '../dates';
import { METHOD_LABELS } from '../processing/labels';
import { ADJUSTMENT_REASON_LABELS, ROAST_LEVEL_LABELS } from './labels';
import { roastingKeys, useRoastedWeighings, useRoastingTrace } from './queries';
import { PageTitle } from '../components/PageTitle';
import { LoadingState } from '../components/States';
import { ScrollTable } from '../components/ScrollTable';
import { CostEntriesCard } from '../costing/CostEntriesCard';

export function RoastingBatchDetailPage() {
  const { id = '' } = useParams();
  const trace = useRoastingTrace(id);
  const batch = trace.data?.roastingBatch;
  const weighings = useRoastedWeighings(batch?.roastedCoffeeLotId);
  const [weighing, setWeighing] = useState(false);

  if (trace.isPending) return <LoadingState label="Memuat…" />;
  if (trace.error || !batch) return <Alert color="red">{trace.error?.message ?? 'Roasting batch tidak ditemukan'}</Alert>;

  return (
    <Stack>
      <Anchor component={Link} to="/roasting-batches" size="sm">
        ← Semua roasting
      </Anchor>
      <Group justify="space-between">
        <PageTitle>{batch.batchCode ?? ''}</PageTitle>
        {batch.roastLevel && <Badge variant="light">{ROAST_LEVEL_LABELS[batch.roastLevel]}</Badge>}
      </Group>

      <SimpleGrid cols={{ base: 2, sm: 4 }}>
        <Field label="Tanggal">{batch.roastDate}</Field>
        <Field label="Green bean masuk">{batch.inputWeightKg} kg</Field>
        <Field label="Hasil">{batch.outputWeightKg} kg</Field>
        <Field label="Susut">{`${batch.roastLossKg} kg (${batch.roastLossPercent}%)`}</Field>
        <Field label="Sisa roasted coffee">{batch.roastedRemainingWeightKg} kg</Field>
      </SimpleGrid>
      {batch.profileNotes && (
        <Card withBorder>
          <Text size="xs" c="dimmed">
            Catatan profil
          </Text>
          <Text style={{ whiteSpace: 'pre-wrap' }}>{batch.profileNotes}</Text>
        </Card>
      )}

      <Card withBorder>
        <Group justify="space-between" mb="sm">
          <Text fw={600}>Timbang ulang roasted coffee</Text>
          <Button size="xs" onClick={() => setWeighing(true)}>
            Timbang ulang
          </Button>
        </Group>
        {weighings.data?.length ? (
          <ScrollTable label="Penimbangan ulang roasted coffee" minWidth={420}>
          <Table>
            <Table.Thead>
              <Table.Tr>
                <Table.Th>Tanggal</Table.Th>
                <Table.Th>Tercatat → timbang</Table.Th>
                <Table.Th>Alasan</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {weighings.data.map((w) => (
                <Table.Tr key={w.id}>
                  <Table.Td>{w.weighedDate}</Table.Td>
                  <Table.Td>{`${w.recordedWeightKg} → ${w.measuredWeightKg} kg (${w.differenceKg} kg)`}</Table.Td>
                  <Table.Td>{w.reason && ADJUSTMENT_REASON_LABELS[w.reason]}</Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
          </ScrollTable>
        ) : (
          <Text size="sm" c="dimmed">
            Belum pernah ditimbang ulang.
          </Text>
        )}
      </Card>

      <CostEntriesCard targetType="ROASTING_BATCH" targetId={batch.id ?? ''} />

      <Origin trace={trace.data} />

      <WeighingModal batch={batch} opened={weighing} onClose={() => setWeighing(false)} />
    </Stack>
  );
}

function Origin({ trace }: { trace: RoastingTrace }) {
  const lineage = trace.greenBean?.lineage ?? [];
  const origin = trace.greenBean?.origin;
  return (
    <Card withBorder>
      <Text fw={600} mb="xs">
        Asal-usul
      </Text>
      <Stack gap={4}>
        {lineage.map((lot) => (
          <Text key={lot.lotId} size="sm">
            {lot.grade === 'UNSORTED' ? 'Lot green bean' : `Lot ${lot.grade}`} {lot.lotCode} · {lot.initialWeightKg} kg
            {lot.sortedDate ? ` · disortir ${lot.sortedDate}` : ''}
          </Text>
        ))}
        {origin?.processingBatch && (
          <Text size="sm">
            Processing {origin.processingBatch.batchCode} ({origin.processingBatch.processingMethod && METHOD_LABELS[origin.processingBatch.processingMethod]}) ·
            cherry {origin.cherryLot?.lotCode}
          </Text>
        )}
        {origin?.purchase && (
          <Text size="sm" c="dimmed">
            Dari {origin.purchase.farmName}
            {origin.purchase.farmOrigin ? `, ${origin.purchase.farmOrigin}` : ''} · {origin.purchase.varietyName} · dibeli {origin.purchase.purchaseDate}
          </Text>
        )}
      </Stack>
    </Card>
  );
}

function WeighingModal({ batch, opened, onClose }: { batch: RoastingBatch; opened: boolean; onClose: () => void }) {
  const queryClient = useQueryClient();
  const narrow = useMediaQuery('(max-width: 600px)');
  const [form, setForm] = useState<Partial<RecordWeighingRequest>>({ weighedDate: today() });

  const record = useMutation({
    mutationFn: (request: RecordWeighingRequest) =>
      api('POST', `/api/v1/roasted-coffee-lots/${batch.roastedCoffeeLotId}/weighings`, request),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: roastingKeys.all });
      void queryClient.invalidateQueries({ queryKey: ['roasted-coffee-lots'] });
      notifications.show({ color: 'green', message: 'Penimbangan tersimpan' });
      setForm({ weighedDate: today() });
      onClose();
    },
  });

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    record.mutate(form as RecordWeighingRequest);
  }

  return (
    <Modal opened={opened} onClose={onClose} title="Timbang ulang roasted coffee" fullScreen={narrow}>
      <form onSubmit={handleSubmit}>
        <Stack>
          {record.error && <Alert color="red">{errorMessage(record.error)}</Alert>}
          <Text size="sm" c="dimmed">
            Tercatat sekarang: {batch.roastedRemainingWeightKg} kg. Selisihnya dicatat sebagai koreksi stok, bukan menimpa riwayat.
          </Text>
          <TextInput type="date" label="Tanggal timbang" max={today()} value={form.weighedDate ?? ''} onChange={(e) => setForm({ ...form, weighedDate: e.currentTarget.value })} required />
          <WeightInput label="Berat hasil timbang (kg)" min={0} onChange={(kg) => setForm({ ...form, measuredWeightKg: kg })} required />
          <Select
            label="Alasan"
            data={Object.entries(ADJUSTMENT_REASON_LABELS).map(([value, label]) => ({ value, label }))}
            value={form.reason ?? null}
            onChange={(value) => setForm({ ...form, reason: (value as AdjustmentReason) ?? undefined })}
            required
          />
          <Textarea label="Catatan (opsional)" maxLength={500} value={form.notes ?? ''} onChange={(e) => setForm({ ...form, notes: e.currentTarget.value || undefined })} />
          <Button type="submit" loading={record.isPending}>
            Simpan
          </Button>
        </Stack>
      </form>
    </Modal>
  );
}

