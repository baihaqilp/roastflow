import { Alert, Badge, Button, Card, Group, Loader, Modal, Select, Stack, Text, TextInput, Textarea, Title } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { ApiError, api } from '../api/client';
import { WeightInput } from '../components/WeightInput';
import type { CreateRoastingBatchRequest, GreenBeanLot, RoastLevel, RoastingBatch } from '../api/types';
import { today } from '../dates';
import { METHOD_LABELS } from '../processing/labels';
import { ROAST_LEVEL_LABELS } from './labels';
import { roastingKeys, useRoastableLots } from './queries';
import { isRested, roastLossPercent } from './roastingRules';

export function RoastableLotsPage() {
  const lots = useRoastableLots();
  const narrow = useMediaQuery('(max-width: 600px)');
  const [roasting, setRoasting] = useState<GreenBeanLot | null>(null);

  return (
    <Stack>
      <Title order={3}>Siap roasting</Title>
      <Text size="sm" c="dimmed">
        Lot GOOD hasil sortir yang masih punya stok.
      </Text>

      {lots.isPending && <Loader />}
      {lots.error && <Alert color="red">{lots.error.message}</Alert>}
      {lots.data?.content.length === 0 && <Text c="dimmed">Belum ada lot GOOD yang tersedia.</Text>}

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
        {create.error && <Alert color="red">{create.error instanceof ApiError ? create.error.message : 'Gagal menyimpan'}</Alert>}
        <TextInput label="Kode roasting" maxLength={50} value={form.batchCode ?? ''} onChange={(e) => setForm({ ...form, batchCode: e.currentTarget.value })} required />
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
