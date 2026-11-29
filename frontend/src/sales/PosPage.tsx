import { ActionIcon, Alert, Button, Card, Group, Modal, NumberInput, SegmentedControl, SimpleGrid, Stack, Text, TextInput, Title } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { api, errorMessage } from '../api/client';
import type { CreateSaleRequest, PaymentMethod, Sale, Sellable, SellableLot } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { PageTitle } from '../components/PageTitle';
import { EmptyState, LoadingState, QueryError } from '../components/States';
import { WeightInput } from '../components/WeightInput';
import { today } from '../dates';
import { addPiece, lineAmountCents, PAYMENT_LABELS, rupiahFromCents, setPieces, subtotalCents, type CartLine } from './cart';
import { rupiah } from './ProductsPage';

export const sellableKey = ['sales', 'sellable'];

export function PosPage() {
  const narrow = useMediaQuery('(max-width: 600px)');
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const sellable = useQuery({ queryKey: sellableKey, queryFn: () => api<Sellable>('GET', '/api/v1/sales/sellable') });
  const [lines, setLines] = useState<CartLine[]>([]);
  const [weighing, setWeighing] = useState<SellableLot | null>(null);
  const [saleDate, setSaleDate] = useState(today());
  const [discount, setDiscount] = useState<number | undefined>();
  const [discountReason, setDiscountReason] = useState('');
  const [payment, setPayment] = useState<PaymentMethod>('CASH');
  const [cashReceived, setCashReceived] = useState<number | undefined>();

  const subtotal = subtotalCents(lines);
  const discountCents = Math.round((discount ?? 0) * 100);
  const total = subtotal - discountCents;
  const change = cashReceived === undefined ? null : Math.round(cashReceived * 100) - total;
  const problem =
    lines.length === 0
      ? 'Keranjang masih kosong'
      : discountCents > subtotal
        ? 'Diskon melebihi subtotal'
        : discountCents > 0 && discountReason.trim() === ''
          ? 'Isi alasan diskon'
          : payment === 'CASH' && (change === null || change < 0)
            ? 'Uang diterima kurang dari total'
            : null;

  const create = useApiMutation((request: CreateSaleRequest) => api<Sale>('POST', '/api/v1/sales', request), {
    invalidate: [sellableKey, ['sales']],
    success: (sale) => `Nota ${sale.code} tersimpan`,
    onSuccess: (sale) => {
      setLines([]);
      void queryClient.invalidateQueries({ queryKey: sellableKey });
      navigate(`/sales/${sale.id}`);
    },
  });

  function submit() {
    create.mutate({
      saleDate,
      lines: lines.map((line) => ({ lineType: line.lineType, sourceId: line.sourceId, quantity: line.quantity })),
      discount: discountCents > 0 ? discountCents / 100 : undefined,
      discountReason: discountCents > 0 ? discountReason.trim() : undefined,
      paymentMethod: payment,
      cashReceived: payment === 'CASH' ? cashReceived : undefined,
    });
  }

  const empty = sellable.data && sellable.data.products?.length === 0 && sellable.data.lots?.length === 0;

  return (
    <Stack>
      <PageTitle>Kasir</PageTitle>
      {sellable.isPending && <LoadingState label="Memuat barang…" />}
      {sellable.error && <QueryError error={sellable.error} onRetry={() => void sellable.refetch()} />}
      {empty && <EmptyState>Belum ada barang yang bisa dijual. Kemasan perlu dikemas dulu; curah perlu harga per kg dari Owner.</EmptyState>}

      {(sellable.data?.products?.length ?? 0) > 0 && (
        <Stack gap="xs">
          <Title order={2} size="h5">
            Kemasan
          </Title>
          <SimpleGrid cols={{ base: 1, xs: 2 }}>
            {sellable.data?.products?.map((product) => (
              <Card key={product.productId} withBorder padding="sm">
                <Group justify="space-between" wrap="nowrap">
                  <Stack gap={0}>
                    <Text fw={600}>{product.name}</Text>
                    <Text size="sm" c="dimmed">
                      {rupiah.format(product.price ?? 0)} · stok {product.availablePcs} pcs
                    </Text>
                  </Stack>
                  <Button
                    size="sm"
                    aria-label={`Tambah 1 ${product.name}`}
                    onClick={() =>
                      setLines(addPiece(lines, { productId: product.productId ?? '', name: product.name ?? '', price: product.price ?? 0, availablePcs: product.availablePcs ?? 0 }))
                    }
                  >
                    + 1
                  </Button>
                </Group>
              </Card>
            ))}
          </SimpleGrid>
        </Stack>
      )}

      {(sellable.data?.lots?.length ?? 0) > 0 && (
        <Stack gap="xs">
          <Title order={2} size="h5">
            Curah per kg
          </Title>
          <SimpleGrid cols={{ base: 1, xs: 2 }}>
            {sellable.data?.lots?.map((lot) => (
              <Card key={lot.lotId} withBorder padding="sm">
                <Group justify="space-between" wrap="nowrap">
                  <Stack gap={0}>
                    <Text fw={600}>
                      {lot.lotType === 'ROASTED_COFFEE' ? 'Roasted' : 'Green bean'} {lot.lotCode}
                    </Text>
                    <Text size="sm" c="dimmed">
                      {rupiah.format(lot.pricePerKg ?? 0)}/kg · sisa {lot.remainingKg} kg
                    </Text>
                  </Stack>
                  <Button size="sm" variant="light" onClick={() => setWeighing(lot)}>
                    Timbang
                  </Button>
                </Group>
              </Card>
            ))}
          </SimpleGrid>
        </Stack>
      )}

      <Card withBorder>
        <Stack gap="sm">
          <Title order={2} size="h5">
            Keranjang
          </Title>
          {lines.length === 0 && <EmptyState>Ketuk + 1 pada kemasan atau Timbang pada curah untuk menambah barang.</EmptyState>}
          {lines.map((line) => (
            <Group key={line.key} justify="space-between" wrap="nowrap">
              <Stack gap={0}>
                <Text size="sm" fw={600}>
                  {line.label}
                </Text>
                <Text size="sm" c="dimmed">
                  {line.lineType === 'PACKAGED' ? `${line.quantity} pcs` : `${line.quantity} kg`} × {rupiah.format(line.unitPrice)} = {rupiahFromCents(lineAmountCents(line))}
                </Text>
              </Stack>
              <Group gap={4} wrap="nowrap">
                {line.lineType === 'PACKAGED' && (
                  <ActionIcon variant="light" size="lg" aria-label={`Kurangi 1 ${line.label}`} onClick={() => setLines(setPieces(lines, line.key, line.quantity - 1))}>
                    −
                  </ActionIcon>
                )}
                <ActionIcon variant="light" color="red" size="lg" aria-label={`Hapus ${line.label}`} onClick={() => setLines(setPieces(lines, line.key, 0))}>
                  ×
                </ActionIcon>
              </Group>
            </Group>
          ))}
          <Text fw={600}>Subtotal {rupiahFromCents(subtotal)}</Text>
          <NumberInput label="Diskon (Rp, opsional)" min={0} decimalScale={2} thousandSeparator="." decimalSeparator="," onChange={(value) => setDiscount(typeof value === 'number' ? value : undefined)} />
          {discountCents > 0 && <TextInput label="Alasan diskon" maxLength={200} value={discountReason} onChange={(e) => setDiscountReason(e.currentTarget.value)} required />}
          <Text fw={700} size="lg">
            Total {rupiahFromCents(total)}
          </Text>
          <Stack gap={4}>
            <Text size="sm" fw={500} id="payment-label">
              Cara bayar
            </Text>
            <SegmentedControl
              aria-labelledby="payment-label"
              value={payment}
              onChange={(value) => setPayment(value as PaymentMethod)}
              data={Object.entries(PAYMENT_LABELS).map(([value, label]) => ({ value, label }))}
            />
          </Stack>
          {payment === 'CASH' && (
            <NumberInput
              label="Uang diterima (Rp)"
              min={0}
              decimalScale={2}
              thousandSeparator="."
              decimalSeparator=","
              onChange={(value) => setCashReceived(typeof value === 'number' ? value : undefined)}
              description={change !== null && change >= 0 ? `Kembalian ${rupiahFromCents(change)}` : undefined}
            />
          )}
          <TextInput type="date" label="Tanggal jual" value={saleDate} max={today()} onChange={(e) => setSaleDate(e.currentTarget.value)} required />
          {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
          {problem && lines.length > 0 && (
            <Text size="sm" c="red.9">
              {problem}
            </Text>
          )}
          <Button size="md" onClick={submit} disabled={problem !== null} loading={create.isPending}>
            Simpan & buat nota
          </Button>
        </Stack>
      </Card>

      <Modal opened={weighing !== null} onClose={() => setWeighing(null)} title={`Timbang ${weighing?.lotCode ?? ''}`} fullScreen={narrow}>
        {weighing && (
          <WeighForm
            lot={weighing}
            onAdd={(kg) => {
              const key = `${weighing.lotType}:${weighing.lotId}:${lines.length}`;
              setLines([
                ...lines,
                {
                  key,
                  lineType: weighing.lotType === 'ROASTED_COFFEE' ? 'ROASTED_BULK' : 'GREEN_BEAN_BULK',
                  sourceId: weighing.lotId ?? '',
                  label: `${weighing.lotType === 'ROASTED_COFFEE' ? 'Roasted' : 'Green bean'} ${weighing.lotCode}`,
                  unitPrice: weighing.pricePerKg ?? 0,
                  quantity: kg,
                  max: weighing.remainingKg ?? 0,
                },
              ]);
              setWeighing(null);
            }}
          />
        )}
      </Modal>
    </Stack>
  );
}

function WeighForm({ lot, onAdd }: { lot: SellableLot; onAdd: (kg: number) => void }) {
  const [kg, setKg] = useState<number | undefined>();
  const tooMuch = kg !== undefined && kg > (lot.remainingKg ?? 0);
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        if (kg !== undefined && !tooMuch) onAdd(kg);
      }}
    >
      <Stack>
        <WeightInput
          label="Berat (kg)"
          description={`Sisa ${lot.remainingKg} kg · ${rupiah.format(lot.pricePerKg ?? 0)} per kg`}
          min={0.001}
          onChange={setKg}
          error={tooMuch ? `Melebihi sisa ${lot.remainingKg} kg` : undefined}
          required
        />
        {kg !== undefined && !tooMuch && <Text size="sm">Jumlah {rupiahFromCents(lineAmountCents({ unitPrice: lot.pricePerKg ?? 0, quantity: kg }))}</Text>}
        <Button type="submit" disabled={kg === undefined || tooMuch}>
          Tambah ke keranjang
        </Button>
      </Stack>
    </form>
  );
}
