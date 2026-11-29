import { Alert, Button, Card, Group, Modal, NumberInput, Pagination, Select, Stack, Text, TextInput } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import type { CreatePackagingRunRequest, PackableProduct, PackagingRun, Page, RoastingBatch } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { PageTitle } from '../components/PageTitle';
import { EmptyState, LoadingState, QueryError } from '../components/States';
import { WeightInput } from '../components/WeightInput';
import { today } from '../dates';
import { packagingLossKg, packedGrams } from './packagingRules';
import { GRIND_LABELS } from './ProductsPage';

const runsKey = ['packaging-runs'];

export function PackagingPage() {
  const narrow = useMediaQuery('(max-width: 600px)');
  const [packing, setPacking] = useState(false);
  const [page, setPage] = useState(1);
  const runs = useQuery({ queryKey: [...runsKey, page], queryFn: () => api<Page<PackagingRun>>('GET', `/api/v1/packaging-runs?page=${page - 1}&size=20`) });

  return (
    <Stack>
      <Group justify="space-between">
        <PageTitle>Pengemasan</PageTitle>
        <Button onClick={() => setPacking(true)}>Kemas</Button>
      </Group>
      <Text size="sm" c="dimmed">
        Roasted coffee yang dikemas menjadi pcs produk. Berat yang diambil dari lot dicatat apa adanya; selisihnya dengan berat bersih adalah susut kemasan.
      </Text>
      {runs.isPending && <LoadingState label="Memuat pengemasan…" />}
      {runs.error && <QueryError error={runs.error} onRetry={() => void runs.refetch()} />}
      {runs.data?.content.length === 0 && <EmptyState>Belum ada pengemasan. Catat dengan tombol Kemas.</EmptyState>}
      {runs.data?.content.map((run) => (
        <Card key={run.id} withBorder>
          <Stack gap={2}>
            <Group justify="space-between">
              <Text fw={600}>{run.code}</Text>
              <Text size="sm">
                sisa {run.remainingPcs} / {run.pcs} pcs
              </Text>
            </Group>
            <Text size="sm">
              {run.productName} · {run.grind && GRIND_LABELS[run.grind]}
            </Text>
            <Text size="sm" c="dimmed">
              {run.packedDate} · dari {run.roastingBatchCode} · diambil {run.roastedUsedKg} kg, susut {run.packagingLossKg} kg
            </Text>
          </Stack>
        </Card>
      ))}
      {(runs.data?.totalPages ?? 0) > 1 && <Pagination total={runs.data?.totalPages ?? 1} value={page} onChange={setPage} aria-label="Halaman pengemasan" />}
      <Modal opened={packing} onClose={() => setPacking(false)} title="Kemas roasted coffee" fullScreen={narrow}>
        <PackForm onDone={() => setPacking(false)} />
      </Modal>
    </Stack>
  );
}

function PackForm({ onDone }: { onDone: () => void }) {
  const [form, setForm] = useState<Partial<CreatePackagingRunRequest>>({ packedDate: today() });
  const products = useQuery({ queryKey: [...runsKey, 'products'], queryFn: () => api<PackableProduct[]>('GET', '/api/v1/packaging-runs/products') });
  const roasts = useQuery({ queryKey: ['roasting-batches', 'packable'], queryFn: () => api<Page<RoastingBatch>>('GET', '/api/v1/roasting-batches?page=0&size=100') });
  const create = useApiMutation((request: CreatePackagingRunRequest) => api<PackagingRun>('POST', '/api/v1/packaging-runs', request), {
    invalidate: [runsKey, ['roasting-batches']],
    success: (run) => `${run.code}: ${run.pcs} pcs ${run.productName}, susut ${run.packagingLossKg} kg`,
    onSuccess: onDone,
  });

  const product = products.data?.find((candidate) => candidate.id === form.productId);
  const roast = roasts.data?.content.find((candidate) => candidate.roastedCoffeeLotId === form.roastedCoffeeLotId);
  const packed = packedGrams(form.pcs, product?.netWeightG);
  const loss = packagingLossKg(form.roastedUsedKg, form.pcs, product?.netWeightG);

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    create.mutate(form as CreatePackagingRunRequest);
  }

  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
        {(products.error ?? roasts.error) && <Alert color="red">{errorMessage(products.error ?? roasts.error)}</Alert>}
        <Select
          label="Roasted coffee"
          data={(roasts.data?.content ?? [])
            .filter((batch) => (batch.roastedRemainingWeightKg ?? 0) > 0)
            .map((batch) => ({ value: batch.roastedCoffeeLotId ?? '', label: `${batch.batchCode} · sisa ${batch.roastedRemainingWeightKg} kg` }))}
          value={form.roastedCoffeeLotId ?? null}
          onChange={(value) => setForm({ ...form, roastedCoffeeLotId: value ?? undefined })}
          nothingFoundMessage="Tidak ada roasted coffee yang masih punya stok"
          searchable
          required
        />
        <Select
          label="Produk"
          data={(products.data ?? []).map((candidate) => ({
            value: candidate.id ?? '',
            label: `${candidate.name} · ${candidate.netWeightG} g ${candidate.grind ? GRIND_LABELS[candidate.grind] : ''}`,
          }))}
          value={form.productId ?? null}
          onChange={(value) => setForm({ ...form, productId: value ?? undefined })}
          nothingFoundMessage="Belum ada produk aktif; Owner membuatnya di Produk & harga"
          searchable
          required
        />
        <TextInput
          type="date"
          label="Tanggal kemas"
          value={form.packedDate ?? ''}
          min={roast?.roastDate}
          max={today()}
          onChange={(e) => setForm({ ...form, packedDate: e.currentTarget.value })}
          required
        />
        <NumberInput label="Jumlah (pcs)" min={1} max={100000} allowDecimal={false} onChange={(value) => setForm({ ...form, pcs: typeof value === 'number' ? value : undefined })} required />
        <WeightInput
          label="Roasted diambil dari lot (kg)"
          description={packed !== null ? `Berat bersih ${packed / 1000} kg; isi berat yang benar-benar diambil, termasuk susut giling` : 'Pilih produk dan jumlah dulu'}
          min={0.001}
          max={roast?.roastedRemainingWeightKg}
          onChange={(kg) => setForm({ ...form, roastedUsedKg: kg })}
          error={loss !== null && loss < 0 ? `Kurang ${-loss} kg dari berat bersih` : undefined}
          required
        />
        {loss !== null && loss >= 0 && <Text size="sm">Perkiraan susut kemasan {loss} kg</Text>}
        <TextInput label="Kode pengemasan" description="Kosongkan untuk dibuat otomatis" maxLength={50} value={form.code ?? ''} onChange={(e) => setForm({ ...form, code: e.currentTarget.value })} />
        <Button type="submit" loading={create.isPending} disabled={loss !== null && loss < 0}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}
