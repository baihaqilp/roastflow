import { Alert, Badge, Button, Card, Group, Modal, Select, Stack, Text, TextInput, Textarea } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { api, errorMessage } from '../api/client';
import { WeightInput } from '../components/WeightInput';
import type { CreateRoastingBatchRequest, GreenBeanLot, RoastLevel, RoastingBatch } from '../api/types';
import { today } from '../dates';
import { METHOD_LABELS } from '../processing/labels';
import { ROAST_LEVEL_LABELS } from './labels';
import { roastingKeys, useRoastableLots } from './queries';
import { isRested, roastLossPercent } from './roastingRules';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError, EmptyState } from '../components/States';

export function RoastableLotsPage() {
  const lots = useRoastableLots();
  const narrow = useMediaQuery('(max-width: 600px)');
  const [roasting, setRoasting] = useState<GreenBeanLot | null>(null);

  return (
    <Stack>
      <PageTitle>Siap roasting</PageTitle>
      <Text size="sm" c="dimmed">
        Lot GOOD hasil sortir yang masih punya stok.
      </Text>

      {lots.isPending && <LoadingState label="Memuat lot…" />}
      {lots.error && <QueryError error={lots.error} onRetry={() => void lots.refetch()} />}
      {lots.data?.content.length === 0 && <EmptyState>Belum ada lot GOOD dengan stok. Lot GOOD muncul setelah green bean disortir.</EmptyState>}

      {lots.data?.content.map((lot) => {
        const rested = isRested(lot.restingEndDate, today());
        return (
          <Card key={lot.id} withBorder>
            <Group justify="space-between" wrap="nowrap">
              <Stack gap={2}>
                <Text fw={600}>{lot.lotCode}</Text>
                <Text size="sm" c="dimmed">
                  {lot.processingMethod && METHOD_LABELS[lot.processingMethod]} · sisa {lot.remainingWeightKg} kg
                </Text>
                {rested ? (
                  <Badge color="green" variant="light">
                    Resting selesai
                  </Badge>
                ) : (
                  <Badge color="yellow" variant="light">
                    Resting sampai {lot.restingEndDate}
                  </Badge>
                )}
              </Stack>
              <Button onClick={() => setRoasting(lot)} disabled={!rested}>
                Roasting
              </Button>
            </Group>
          </Card>
        );
      })}

      <Modal opened={roasting !== null} onClose={() => setRoasting(null)} title={`Roasting ${roasting?.lotCode ?? ''}`} fullScreen={narrow}>
        {roasting && <RoastForm lot={roasting} onDone={() => setRoasting(null)} />}
      </Modal>
    </Stack>
  );
}

function RoastForm({ lot, onDone }: { lot: GreenBeanLot; onDone: () => void }) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [form, setForm] = useState<Partial<CreateRoastingBatchRequest>>({ greenBeanLotId: lot.id, roastDate: today() });

  const create = useMutation({
    mutationFn: (request: CreateRoastingBatchRequest) => api<RoastingBatch>('POST', '/api/v1/roasting-batches', request),
    onSuccess: (batch) => {
      void queryClient.invalidateQueries({ queryKey: roastingKeys.all });
      void queryClient.invalidateQueries({ queryKey: ['green-bean-lots'] });
      notifications.show({ color: 'green', message: `Roasting ${batch.batchCode} tersimpan` });
      onDone();
      navigate(`/roasting-batches/${batch.id}`);
    },
  });

  const loss = roastLossPercent(form.inputWeightKg, form.outputWeightKg);

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    create.mutate(form as CreateRoastingBatchRequest);
  }

  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
        <TextInput label="Kode roasting" description="Kosongkan untuk dibuat otomatis" maxLength={50} value={form.batchCode ?? ''} onChange={(e) => setForm({ ...form, batchCode: e.currentTarget.value })} />
        <TextInput
          type="date"
          label="Tanggal roasting"
          value={form.roastDate ?? ''}
          min={lot.restingEndDate}
          max={today()}
          onChange={(e) => setForm({ ...form, roastDate: e.currentTarget.value })}
          required
        />
        <WeightInput
          label="Green bean masuk (kg)"
          description={`Sisa lot ${lot.remainingWeightKg} kg`}
          min={0.001}
          max={lot.remainingWeightKg}
          onChange={(kg) => setForm({ ...form, inputWeightKg: kg })}
          required
        />
        <WeightInput
          label="Hasil roasting (kg)"
          description={loss !== null ? `Perkiraan susut ${loss}% (angka resmi dihitung server)` : 'Harus lebih ringan dari green bean masuk'}
          min={0.001}
          onChange={(kg) => setForm({ ...form, outputWeightKg: kg })}
          required
        />
        <Select
          label="Roast level"
          data={Object.entries(ROAST_LEVEL_LABELS).map(([value, label]) => ({ value, label }))}
          value={form.roastLevel ?? null}
          onChange={(value) => setForm({ ...form, roastLevel: (value as RoastLevel) ?? undefined })}
          required
        />
        <Textarea
          label="Catatan profil (opsional)"
          placeholder="Charge, first crack, drop…"
          maxLength={500}
          value={form.profileNotes ?? ''}
          onChange={(e) => setForm({ ...form, profileNotes: e.currentTarget.value || undefined })}
        />
        <Button type="submit" loading={create.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}
