import { Alert, Badge, Button, Card, Group, Modal, NumberInput, SegmentedControl, Stack, Switch, Tabs, Text, TextInput } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import type { BulkLotType, BulkPrice, CreateProductRequest, GreenBeanLot, Grind, Page, Product, RoastingBatch } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { PageTitle } from '../components/PageTitle';
import { bulkLotLabel } from './cart';
import { EmptyState, LoadingState, QueryError } from '../components/States';

export const rupiah = new Intl.NumberFormat('id-ID', { style: 'currency', currency: 'IDR', maximumFractionDigits: 2 });
export const GRIND_LABELS: Record<Grind, string> = { BEAN: 'Biji', GROUND: 'Bubuk' };

const productsKey = ['products'];
const bulkPricesKey = ['bulk-prices'];

export function ProductsPage() {
  return (
    <Stack>
      <PageTitle>Produk & harga</PageTitle>
      <Tabs defaultValue="products" keepMounted={false}>
        <Tabs.List>
          <Tabs.Tab value="products">Produk kemasan</Tabs.Tab>
          <Tabs.Tab value="bulk">Harga curah per kg</Tabs.Tab>
        </Tabs.List>
        <Tabs.Panel value="products" pt="md">
          <ProductsPanel />
        </Tabs.Panel>
        <Tabs.Panel value="bulk" pt="md">
          <BulkPricesPanel />
        </Tabs.Panel>
      </Tabs>
    </Stack>
  );
}

function ProductsPanel() {
  const narrow = useMediaQuery('(max-width: 600px)');
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<Product | null>(null);
  const products = useQuery({ queryKey: productsKey, queryFn: () => api<Page<Product>>('GET', '/api/v1/products?page=0&size=100') });

  return (
    <Stack>
      <Group justify="space-between">
        <Text size="sm" c="dimmed">
          Dijual per pcs. Berat bersih dan jenis gilingan tidak bisa diubah setelah dibuat.
        </Text>
        <Button onClick={() => setCreating(true)}>Produk baru</Button>
      </Group>
      {products.isPending && <LoadingState label="Memuat produk…" />}
      {products.error && <QueryError error={products.error} onRetry={() => void products.refetch()} />}
      {products.data?.content.length === 0 && <EmptyState>Belum ada produk. Tambahkan dengan tombol Produk baru.</EmptyState>}
      {products.data?.content.map((product) => (
        <Card key={product.id} withBorder>
          <Group justify="space-between" wrap="nowrap">
            <Stack gap={2}>
              <Group gap="xs">
                <Text fw={600}>{product.name}</Text>
                {!product.active && <Badge color="gray">Nonaktif</Badge>}
              </Group>
              <Text size="sm" c="dimmed">
                {product.netWeightG} g · {product.grind && GRIND_LABELS[product.grind]} · {rupiah.format(product.price ?? 0)} · kemasan{' '}
                {rupiah.format(product.packagingCostPerPcs ?? 0)}/pcs
              </Text>
            </Stack>
            <Button size="xs" variant="light" onClick={() => setEditing(product)}>
              Ubah
            </Button>
          </Group>
        </Card>
      ))}
      <Modal opened={creating} onClose={() => setCreating(false)} title="Produk baru" fullScreen={narrow}>
        <CreateProductForm onDone={() => setCreating(false)} />
      </Modal>
      <Modal opened={editing !== null} onClose={() => setEditing(null)} title={`Ubah ${editing?.name ?? ''}`} fullScreen={narrow}>
        {editing && <EditProductForm product={editing} onDone={() => setEditing(null)} />}
      </Modal>
    </Stack>
  );
}

function CreateProductForm({ onDone }: { onDone: () => void }) {
  const [form, setForm] = useState<Partial<CreateProductRequest>>({ grind: 'BEAN' });
  const create = useApiMutation((request: CreateProductRequest) => api<Product>('POST', '/api/v1/products', request), {
    invalidate: [productsKey],
    success: (product) => `Produk ${product.name} dibuat`,
    onSuccess: onDone,
  });
  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    create.mutate(form as CreateProductRequest);
  }
  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
        <TextInput label="Nama produk" description="Mis. Natural Banjarnegara 250 g" maxLength={100} onChange={(e) => setForm({ ...form, name: e.currentTarget.value })} required />
        <NumberInput label="Berat bersih (gram)" min={1} max={100000} allowDecimal={false} onChange={(value) => setForm({ ...form, netWeightG: typeof value === 'number' ? value : undefined })} required />
        <Stack gap={4}>
          <Text size="sm" fw={500} id="grind-label">
            Gilingan
          </Text>
          <SegmentedControl
            aria-labelledby="grind-label"
            value={form.grind}
            onChange={(value) => setForm({ ...form, grind: value as Grind })}
            data={Object.entries(GRIND_LABELS).map(([value, label]) => ({ value, label }))}
          />
        </Stack>
        <PriceInput label="Harga per pcs (Rp)" onChange={(price) => setForm({ ...form, price })} />
        <PackagingCostInput onChange={(packagingCostPerPcs) => setForm({ ...form, packagingCostPerPcs })} />
        <Button type="submit" loading={create.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}

function EditProductForm({ product, onDone }: { product: Product; onDone: () => void }) {
  const [price, setPrice] = useState<number | undefined>(product.price);
  const [active, setActive] = useState(product.active ?? true);
  const [packagingCost, setPackagingCost] = useState<number | undefined>(product.packagingCostPerPcs);
  const update = useApiMutation((request: { price: number; active: boolean; packagingCostPerPcs?: number }) => api<Product>('PUT', `/api/v1/products/${product.id}`, request), {
    invalidate: [productsKey],
    success: (saved) => `${saved.name} disimpan`,
    onSuccess: onDone,
  });
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        if (price !== undefined) update.mutate({ price, active, packagingCostPerPcs: packagingCost ?? 0 });
      }}
    >
      <Stack>
        {update.error && <Alert color="red">{errorMessage(update.error)}</Alert>}
        <Text size="sm" c="dimmed">
          {product.netWeightG} g · {product.grind && GRIND_LABELS[product.grind]}. Harga baru hanya berlaku untuk penjualan berikutnya.
        </Text>
        <PriceInput label="Harga per pcs (Rp)" defaultValue={product.price} onChange={setPrice} />
        <PackagingCostInput defaultValue={product.packagingCostPerPcs} onChange={setPackagingCost} />
        <Switch label="Aktif (tampil di kasir)" checked={active} onChange={(e) => setActive(e.currentTarget.checked)} />
        <Button type="submit" loading={update.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}

// Uncontrolled like the purchase price field, so typing a decimal separator never wipes what was typed.
function PriceInput({ label, defaultValue, onChange }: { label: string; defaultValue?: number; onChange: (price: number | undefined) => void }) {
  return (
    <NumberInput
      label={label}
      min={0.01}
      decimalScale={2}
      thousandSeparator="."
      decimalSeparator=","
      defaultValue={defaultValue}
      onChange={(value) => onChange(typeof value === 'number' ? value : undefined)}
      required
    />
  );
}

// Owner-only cost of pouch, label and valve; it is added to the coffee in each piece when costing (ADR-033).
function PackagingCostInput({ defaultValue, onChange }: { defaultValue?: number; onChange: (cost: number | undefined) => void }) {
  return (
    <NumberInput
      label="Biaya kemasan per pcs (Rp)"
      description="Pouch, label, valve; untuk menghitung modal. Kosong berarti Rp 0"
      min={0}
      decimalScale={2}
      thousandSeparator="."
      decimalSeparator=","
      defaultValue={defaultValue}
      onChange={(value) => onChange(typeof value === 'number' ? value : undefined)}
    />
  );
}

interface SellableLot {
  lotType: BulkLotType;
  lotId: string;
  label: string;
  remainingKg: number;
  reject: boolean;
}

function BulkPricesPanel() {
  const narrow = useMediaQuery('(max-width: 600px)');
  const [pricing, setPricing] = useState<SellableLot | null>(null);
  const greenLots = useQuery({
    queryKey: ['green-bean-lots', 'GOOD', 'AVAILABLE'],
    queryFn: () => api<Page<GreenBeanLot>>('GET', '/api/v1/green-bean-lots?grade=GOOD&status=AVAILABLE&page=0&size=100'),
  });
  const rejectLots = useQuery({
    queryKey: ['green-bean-lots', 'DEFECT', 'AVAILABLE'],
    queryFn: () => api<Page<GreenBeanLot>>('GET', '/api/v1/green-bean-lots?grade=DEFECT&status=AVAILABLE&page=0&size=100'),
  });
  const roasts = useQuery({ queryKey: ['roasting-batches'], queryFn: () => api<Page<RoastingBatch>>('GET', '/api/v1/roasting-batches?page=0&size=100') });
  const prices = useQuery({ queryKey: bulkPricesKey, queryFn: () => api<Page<BulkPrice>>('GET', '/api/v1/bulk-prices?page=0&size=100') });

  const priceOf = new Map((prices.data?.content ?? []).map((price) => [`${price.lotType}:${price.lotId}`, price.pricePerKg]));
  const lots: SellableLot[] = [
    ...(roasts.data?.content ?? [])
      .filter((roast) => (roast.roastedRemainingWeightKg ?? 0) > 0)
      .map((roast) => ({
        lotType: 'ROASTED_COFFEE' as const,
        lotId: roast.roastedCoffeeLotId ?? '',
        label: bulkLotLabel('ROASTED_COFFEE', roast.batchCode),
        remainingKg: roast.roastedRemainingWeightKg ?? 0,
        reject: false,
      })),
    ...[...(greenLots.data?.content ?? []), ...(rejectLots.data?.content ?? [])].map((lot) => ({
      lotType: 'GREEN_BEAN' as const,
      lotId: lot.id ?? '',
      label: bulkLotLabel('GREEN_BEAN', lot.lotCode, lot.grade),
      remainingKg: lot.remainingWeightKg ?? 0,
      reject: lot.grade === 'DEFECT',
    })),
  ];
  const failed = greenLots.error ?? rejectLots.error ?? roasts.error ?? prices.error;

  return (
    <Stack>
      <Text size="sm" c="dimmed">
        Untuk dijual per berat: lot roasted, green bean GOOD, dan reject (DEFECT) yang masih punya stok. Lot tanpa harga belum bisa dijual.
      </Text>
      {(greenLots.isPending || rejectLots.isPending || roasts.isPending || prices.isPending) && <LoadingState label="Memuat lot…" />}
      {failed && (
        <QueryError
          error={failed}
          onRetry={() => {
            void greenLots.refetch();
            void rejectLots.refetch();
            void roasts.refetch();
            void prices.refetch();
          }}
        />
      )}
      {!failed && greenLots.data && rejectLots.data && roasts.data && lots.length === 0 && (
        <EmptyState>Belum ada lot roasted, green bean GOOD, atau reject yang masih punya stok.</EmptyState>
      )}
      {lots.map((lot) => {
        const price = priceOf.get(`${lot.lotType}:${lot.lotId}`);
        return (
          <Card key={`${lot.lotType}:${lot.lotId}`} withBorder>
            <Group justify="space-between" wrap="nowrap">
              <Stack gap={2}>
                <Group gap="xs">
                  <Text fw={600}>{lot.label}</Text>
                  {lot.reject && <Badge color="orange">Reject</Badge>}
                </Group>
                <Text size="sm" c="dimmed">
                  Sisa {lot.remainingKg} kg · {price === undefined ? 'belum ada harga' : `${rupiah.format(price)} per kg`}
                </Text>
              </Stack>
              <Button size="xs" variant="light" onClick={() => setPricing(lot)}>
                Atur harga
              </Button>
            </Group>
          </Card>
        );
      })}
      <Modal opened={pricing !== null} onClose={() => setPricing(null)} title={`Harga ${pricing?.label ?? ''}`} fullScreen={narrow}>
        {pricing && <BulkPriceForm lot={pricing} current={priceOf.get(`${pricing.lotType}:${pricing.lotId}`)} onDone={() => setPricing(null)} />}
      </Modal>
    </Stack>
  );
}

function BulkPriceForm({ lot, current, onDone }: { lot: SellableLot; current?: number; onDone: () => void }) {
  const [price, setPrice] = useState<number | undefined>(current);
  const path = `/api/v1/bulk-prices/${lot.lotType}/${lot.lotId}`;
  const save = useApiMutation((pricePerKg: number) => api<BulkPrice>('PUT', path, { pricePerKg }), {
    invalidate: [bulkPricesKey],
    success: (saved) => `Harga ${lot.label} ${rupiah.format(saved.pricePerKg ?? 0)} per kg`,
    onSuccess: onDone,
  });
  const remove = useApiMutation(() => api<void>('DELETE', path), {
    invalidate: [bulkPricesKey],
    success: () => `Harga ${lot.label} dihapus; lot ini tidak bisa dijual curah`,
    onSuccess: onDone,
  });
  const failure = save.error ?? remove.error;
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        if (price !== undefined) save.mutate(price);
      }}
    >
      <Stack>
        {failure && <Alert color="red">{errorMessage(failure)}</Alert>}
        <PriceInput label="Harga per kg (Rp)" defaultValue={current} onChange={setPrice} />
        <Group justify="space-between">
          {current !== undefined ? (
            <Button variant="light" color="red" onClick={() => remove.mutate(undefined)} loading={remove.isPending}>
              Hapus harga
            </Button>
          ) : (
            <span />
          )}
          <Button type="submit" loading={save.isPending}>
            Simpan
          </Button>
        </Group>
      </Stack>
    </form>
  );
}
