import { ActionIcon, Alert, Button, Card, Group, Modal, NumberInput, SegmentedControl, SimpleGrid, Stack, Text, TextInput, Textarea, Title } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { api, errorMessage } from '../api/client';
import type { CreateOrderRequest, CreateSaleRequest, PaymentMethod, Sale, Sellable, SellableLot } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { PageTitle } from '../components/PageTitle';
import { EmptyState, LoadingState, QueryError } from '../components/States';
import { WeightInput } from '../components/WeightInput';
import { addDays, today } from '../dates';
import { addPiece, bulkLotLabel, lineAmountCents, rupiahFromCents, setPieces, subtotalCents, type CartLine } from './cart';
import { changeCentsOf, PaymentFields } from './PaymentFields';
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
  const [mode, setMode] = useState<'WALK_IN' | 'ORDER'>('WALK_IN');
  const [customer, setCustomer] = useState({ name: '', phone: '', address: '' });
  const [shipping, setShipping] = useState<number | undefined>();
  // Blank means no due date; otherwise a week after the order, like the invoices the owner already sends.
  const [dueDate, setDueDate] = useState<string | null>(null);
  const [purchaseOrderRef, setPurchaseOrderRef] = useState('');
  const effectiveDueDate = dueDate ?? addDays(saleDate, 7);
  const order = mode === 'ORDER';

  const subtotal = subtotalCents(lines);
  const discountCents = Math.round((discount ?? 0) * 100);
  const shippingCents = order ? Math.round((shipping ?? 0) * 100) : 0;
  const total = subtotal - discountCents + shippingCents;
  const change = changeCentsOf(cashReceived, total);
  const problem =
    lines.length === 0
      ? 'Keranjang masih kosong'
      : discountCents > subtotal
        ? 'Diskon melebihi subtotal'
        : discountCents > 0 && discountReason.trim() === ''
          ? 'Isi alasan diskon'
          : order && (customer.name.trim() === '' || customer.phone.trim() === '')
            ? 'Isi nama dan nomor HP pemesan'
            : !order && payment === 'CASH' && (change === null || change < 0)
              ? 'Uang diterima kurang dari total'
              : null;

  const create = useApiMutation(
    (request: CreateSaleRequest | CreateOrderRequest) => api<Sale>('POST', order ? '/api/v1/sales/orders' : '/api/v1/sales', request),
    {
      invalidate: [sellableKey, ['sales']],
      success: (sale) => (order ? `Pesanan ${sale.code} tersimpan; stok sudah disisihkan` : `Nota ${sale.code} tersimpan`),
      onSuccess: (sale) => {
        setLines([]);
        void queryClient.invalidateQueries({ queryKey: sellableKey });
        navigate(`/sales/${sale.id}`);
      },
    },
  );

  function submit() {
    const common = {
      saleDate,
      lines: lines.map((line) => ({ lineType: line.lineType, sourceId: line.sourceId, quantity: line.quantity })),
      discount: discountCents > 0 ? discountCents / 100 : undefined,
      discountReason: discountCents > 0 ? discountReason.trim() : undefined,
    };
    if (order) {
      create.mutate({
        ...common,
        customerName: customer.name.trim(),
        customerPhone: customer.phone.trim(),
        customerAddress: customer.address.trim() || undefined,
        shippingFee: shippingCents > 0 ? shippingCents / 100 : undefined,
        dueDate: effectiveDueDate || undefined,
        purchaseOrderRef: purchaseOrderRef.trim() || undefined,
      });
    } else {
      create.mutate({ ...common, paymentMethod: payment, cashReceived: payment === 'CASH' ? cashReceived : undefined });
    }
  }

  const empty = sellable.data && sellable.data.products?.length === 0 && sellable.data.lots?.length === 0;

  return (
    <Stack>
      <PageTitle>Kasir</PageTitle>
      <SegmentedControl
        aria-label="Jenis transaksi"
        value={mode}
        onChange={(value) => setMode(value as 'WALK_IN' | 'ORDER')}
        data={[
          { value: 'WALK_IN', label: 'Beli langsung' },
          { value: 'ORDER', label: 'Pesanan WA' },
        ]}
      />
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
                      {bulkLotLabel(lot.lotType, lot.lotCode, lot.grade)}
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
          {order && (
            <>
              <NumberInput label="Ongkir (Rp, opsional)" min={0} decimalScale={2} thousandSeparator="." decimalSeparator="," onChange={(value) => setShipping(typeof value === 'number' ? value : undefined)} />
              <TextInput label="Nama pemesan" maxLength={100} value={customer.name} onChange={(e) => setCustomer({ ...customer, name: e.currentTarget.value })} required />
              <TextInput label="Nomor HP" type="tel" maxLength={30} value={customer.phone} onChange={(e) => setCustomer({ ...customer, phone: e.currentTarget.value })} required />
              <Textarea label="Alamat kirim (opsional)" maxLength={500} value={customer.address} onChange={(e) => setCustomer({ ...customer, address: e.currentTarget.value })} />
              <TextInput
                type="date"
                label="Jatuh tempo (opsional)"
                description="Dicetak di invoice; kosongkan bila bayar saat barang diterima"
                value={effectiveDueDate}
                min={saleDate}
                onChange={(e) => setDueDate(e.currentTarget.value)}
              />
              <TextInput label="No. PO / Kontrak (opsional)" maxLength={100} value={purchaseOrderRef} onChange={(e) => setPurchaseOrderRef(e.currentTarget.value)} />
            </>
          )}
          <Text fw={700} size="lg">
            Total {rupiahFromCents(total)}
          </Text>
          {order ? (
            <Text size="sm" c="dimmed">
              Stok langsung disisihkan. Tandai dibayar dari halaman Pesanan saat uang masuk.
            </Text>
          ) : (
            <PaymentFields payment={payment} onPayment={setPayment} onCash={setCashReceived} changeCents={change} />
          )}
          <TextInput type="date" label={order ? 'Tanggal pesan' : 'Tanggal jual'} value={saleDate} max={today()} onChange={(e) => setSaleDate(e.currentTarget.value)} required />
          {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
          {problem && lines.length > 0 && (
            <Text size="sm" c="red.9">
              {problem}
            </Text>
          )}
          <Button size="md" onClick={submit} disabled={problem !== null} loading={create.isPending}>
            {order ? 'Simpan pesanan' : 'Simpan & buat nota'}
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
                  label: bulkLotLabel(weighing.lotType, weighing.lotCode, weighing.grade),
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
