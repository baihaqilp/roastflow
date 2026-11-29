import { Alert, Badge, Button, Card, Group, Modal, NumberInput, Pagination, SegmentedControl, Select, Stack, Text, TextInput } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useState, type FormEvent } from 'react';
import { Link } from 'react-router';
import { api, errorMessage } from '../api/client';
import type {
  CreateCherryLotRequest,
  CreateGreenBeanLotRequest,
  CreatePurchaseRequest,
  ProcessingMethod,
  Purchase,
  PurchaseCommodity,
} from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { WeightInput } from '../components/WeightInput';
import { today } from '../dates';
import { METHOD_LABELS } from '../processing/labels';
import { procurementKeys, useFarms, usePurchases, useSuppliers, useVarieties } from './queries';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError, EmptyState } from '../components/States';

const rupiah = new Intl.NumberFormat('id-ID', { style: 'currency', currency: 'IDR', maximumFractionDigits: 2 });

export const COMMODITY_LABELS: Record<PurchaseCommodity, string> = { CHERRY: 'Cherry', GREEN_BEAN: 'Green bean' };

export function PurchasesPage() {
  const [page, setPage] = useState(0);
  const narrow = useMediaQuery('(max-width: 600px)');
  const [creating, setCreating] = useState(false);
  const [allocating, setAllocating] = useState<Purchase | null>(null);
  const purchases = usePurchases(page);

  return (
    <Stack>
      <Group justify="space-between">
        <PageTitle>Purchase</PageTitle>
        <Button onClick={() => setCreating(true)}>Purchase baru</Button>
      </Group>

      {purchases.isPending && <LoadingState label="Memuat purchase…" />}
      {purchases.error && <QueryError error={purchases.error} onRetry={() => void purchases.refetch()} />}
      {purchases.data?.content.length === 0 && <EmptyState>Belum ada purchase. Catat pembelian pertama dengan tombol Purchase baru.</EmptyState>}

      {purchases.data?.content.map((purchase) => (
        <Card key={purchase.id} withBorder>
          <Group justify="space-between" wrap="nowrap" align="flex-start">
            <Stack gap={2}>
              <Group gap="xs">
                <Text fw={600}>{purchase.supplierName}</Text>
                {purchase.commodity && <Badge variant="light">{COMMODITY_LABELS[purchase.commodity]}</Badge>}
              </Group>
              <Text size="sm" c="dimmed">
                {purchase.purchaseDate} · {purchase.farmName} · {purchase.varietyName}
              </Text>
              <Text size="sm">
                {purchase.totalWeightKg} kg × {rupiah.format(purchase.pricePerKg ?? 0)} = <b>{rupiah.format(purchase.totalAmount ?? 0)}</b>
              </Text>
            </Stack>
            <Stack gap={6} align="flex-end">
              <Button size="xs" variant="light" onClick={() => setAllocating(purchase)}>
                {purchase.commodity === 'GREEN_BEAN' ? 'Buat lot green bean' : 'Buat cherry lot'}
              </Button>
              <Button size="xs" variant="subtle" component={Link} to={`/traceability/purchases/${purchase.id}`}>
                Lacak
              </Button>
            </Stack>
          </Group>
        </Card>
      ))}

      {purchases.data && purchases.data.totalPages > 1 && (
        <Pagination total={purchases.data.totalPages} value={page + 1} onChange={(value) => setPage(value - 1)} />
      )}

      <Modal opened={creating} onClose={() => setCreating(false)} title="Purchase baru" fullScreen={narrow}>
        <CreatePurchaseForm onDone={() => setCreating(false)} />
      </Modal>
      <Modal opened={allocating !== null} onClose={() => setAllocating(null)} title="Alokasi ke lot" fullScreen={narrow}>
        {allocating?.commodity === 'GREEN_BEAN' ? (
          <GreenBeanLotForm purchase={allocating} onDone={() => setAllocating(null)} />
        ) : (
          allocating && <CherryLotForm purchase={allocating} onDone={() => setAllocating(null)} />
        )}
      </Modal>
    </Stack>
  );
}

function CreatePurchaseForm({ onDone }: { onDone: () => void }) {
  // Selects list the first 100 of each; enough for one business, searchable within that page.
  const suppliers = useSuppliers(0, 100);
  const farms = useFarms(0, 100);
  const varieties = useVarieties(0, 100);
  const [form, setForm] = useState<Partial<CreatePurchaseRequest>>({ purchaseDate: today(), commodity: 'CHERRY' });
  const create = useApiMutation((request: CreatePurchaseRequest) => api<Purchase>('POST', '/api/v1/purchases', request), {
    invalidate: [procurementKeys.purchases],
    success: (purchase) => `Purchase dari ${purchase.supplierName} tersimpan`,
    onSuccess: onDone,
  });

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    create.mutate(form as CreatePurchaseRequest);
  }

  const options = (items?: { id?: string; name?: string }[]) => (items ?? []).map((i) => ({ value: i.id ?? '', label: i.name ?? '' }));

  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
        <SegmentedControl
          data={Object.entries(COMMODITY_LABELS).map(([value, label]) => ({ value, label }))}
          value={form.commodity ?? 'CHERRY'}
          onChange={(value) => setForm({ ...form, commodity: value as PurchaseCommodity })}
        />
        <Select label="Supplier" data={options(suppliers.data?.content)} value={form.supplierId ?? null} onChange={(v) => setForm({ ...form, supplierId: v ?? undefined })} searchable required />
        <Select label="Farm" data={options(farms.data?.content)} value={form.farmId ?? null} onChange={(v) => setForm({ ...form, farmId: v ?? undefined })} searchable required />
        <Select label="Varietas" data={options(varieties.data?.content)} value={form.varietyId ?? null} onChange={(v) => setForm({ ...form, varietyId: v ?? undefined })} searchable required />
        <TextInput type="date" label="Tanggal beli" max={today()} value={form.purchaseDate ?? ''} onChange={(e) => setForm({ ...form, purchaseDate: e.currentTarget.value })} required />
        <WeightInput label="Berat total (kg)" min={0.001} onChange={(kg) => setForm({ ...form, totalWeightKg: kg })} required />
        <NumberInput
          label="Harga per kg (Rp)"
          description="Total dihitung server, dibulatkan ke 2 desimal"
          min={0.01}
          decimalScale={2}
          thousandSeparator="."
          decimalSeparator=","
          onChange={(value) => setForm({ ...form, pricePerKg: typeof value === 'number' ? value : undefined })}
          required
        />
        <Button type="submit" loading={create.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}

function CherryLotForm({ purchase, onDone }: { purchase: Purchase; onDone: () => void }) {
  const [form, setForm] = useState<Partial<CreateCherryLotRequest>>({ purchaseId: purchase.id });
  const create = useApiMutation((request: CreateCherryLotRequest) => api('POST', '/api/v1/cherry-lots', request), {
    invalidate: [['cherry-lots']],
    success: () => `Cherry lot ${form.lotCode} dibuat`,
    onSuccess: onDone,
  });
  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    create.mutate(form as CreateCherryLotRequest);
  }
  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        <Text size="sm" c="dimmed">
          Purchase {purchase.totalWeightKg} kg dari {purchase.supplierName}. Total semua lot tidak boleh melebihi berat purchase.
        </Text>
        {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
        <TextInput label="Kode cherry lot" maxLength={50} value={form.lotCode ?? ''} onChange={(e) => setForm({ ...form, lotCode: e.currentTarget.value })} required />
        <WeightInput label="Berat (kg)" min={0.001} max={purchase.totalWeightKg} onChange={(kg) => setForm({ ...form, initialWeightKg: kg })} required />
        <Button type="submit" loading={create.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}

function GreenBeanLotForm({ purchase, onDone }: { purchase: Purchase; onDone: () => void }) {
  const [form, setForm] = useState<Partial<CreateGreenBeanLotRequest>>({ purchaseId: purchase.id });
  const create = useApiMutation((request: CreateGreenBeanLotRequest) => api('POST', '/api/v1/green-bean-lots', request), {
    invalidate: [['green-bean-lots']],
    success: () => `Lot green bean ${form.lotCode} dibuat`,
    onSuccess: onDone,
  });
  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    create.mutate(form as CreateGreenBeanLotRequest);
  }
  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        <Text size="sm" c="dimmed">
          Pembelian green bean {purchase.totalWeightKg} kg dari {purchase.supplierName}.
        </Text>
        {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
        <TextInput label="Kode lot" maxLength={50} value={form.lotCode ?? ''} onChange={(e) => setForm({ ...form, lotCode: e.currentTarget.value })} required />
        <WeightInput label="Berat (kg)" min={0.001} max={purchase.totalWeightKg} onChange={(kg) => setForm({ ...form, initialWeightKg: kg })} required />
        <Select
          label="Metode proses (dari penjual)"
          data={Object.entries(METHOD_LABELS).map(([value, label]) => ({ value, label }))}
          value={form.processingMethod ?? null}
          onChange={(value) => setForm({ ...form, processingMethod: (value as ProcessingMethod) ?? undefined })}
          required
        />
        <TextInput
          type="date"
          label="Tanggal hulling penjual (opsional)"
          description="Kosongkan bila tidak diketahui; resting dihitung dari tanggal beli"
          max={today()}
          value={form.hullingDate ?? ''}
          onChange={(e) => setForm({ ...form, hullingDate: e.currentTarget.value || undefined })}
        />
        <Button type="submit" loading={create.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}
