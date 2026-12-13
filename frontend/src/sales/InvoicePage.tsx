import { Alert, Anchor, Box, Button, Divider, Group, Paper, SimpleGrid, Stack, Table, Text, Title } from '@mantine/core';
import { useDocumentTitle } from '@mantine/hooks';
import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router';
import { api } from '../api/client';
import type { BusinessProfile, Sale } from '../api/types';
import { hasAnyRole, useSession } from '../auth/useSession';
import { ScrollTable } from '../components/ScrollTable';
import { LoadingState, QueryError } from '../components/States';
import { dayMonthYear } from '../dates';
import { businessProfileKey } from '../settings/BusinessProfilePage';
import { PAYMENT_LABELS } from './cart';
import { rupiah } from './ProductsPage';

const PAID: Sale['status'][] = ['PAID', 'COMPLETED'];

function quantityText(line: NonNullable<Sale['lines']>[number]): string {
  return line.lineType === 'PACKAGED' ? `${line.quantity} pcs` : `${String(line.quantity).replace('.', ',')} kg`;
}

export function invoiceTitle(sale: Sale): string {
  return PAID.includes(sale.status) ? 'INVOICE — LUNAS' : 'INVOICE';
}

export function InvoicePage() {
  const { id = '' } = useParams();
  const session = useSession();
  const sale = useQuery({ queryKey: ['sales', id], queryFn: () => api<Sale>('GET', `/api/v1/sales/${id}`) });
  const profile = useQuery({ queryKey: businessProfileKey, queryFn: () => api<BusinessProfile>('GET', '/api/v1/business-profile') });
  useDocumentTitle(sale.data ? `Invoice ${sale.data.code} · RoastFlow` : 'Invoice · RoastFlow');

  if (sale.isPending || profile.isPending) return <LoadingState label="Memuat invoice…" />;
  if (sale.error) return <QueryError error={sale.error} onRetry={() => void sale.refetch()} />;
  if (profile.error) return <QueryError error={profile.error} onRetry={() => void profile.refetch()} />;
  const data = sale.data;
  const seller = profile.data;

  if (data.channel !== 'ORDER') {
    return (
      <Alert color="yellow" title="Tidak ada invoice">
        Invoice hanya untuk pesanan. Penjualan langsung sudah lunas; pakai{' '}
        <Anchor component={Link} to={`/sales/${id}`}>
          nota
        </Anchor>
        .
      </Alert>
    );
  }

  const canceled = data.status === 'CANCELED';
  const notes = (seller.invoiceNotes ?? '').split('\n').filter((note) => note.trim() !== '');

  return (
    <Stack>
      {!seller.businessName && (
        <Alert color="yellow" title="Data usaha belum diisi" className="no-print">
          {hasAnyRole(session, 'OWNER') ? (
            <>
              Kop dan rekening kosong di invoice.{' '}
              <Anchor component={Link} to="/business-profile">
                Isi data usaha
              </Anchor>
              .
            </>
          ) : (
            'Kop dan rekening kosong di invoice. Minta Owner mengisi Data usaha.'
          )}
        </Alert>
      )}
      {canceled && (
        <Alert color="red" title="Pesanan dibatalkan" className="no-print">
          Invoice ini tidak berlaku lagi dan tidak bisa dicetak.
        </Alert>
      )}
      <Paper withBorder p={{ base: 'md', sm: 'xl' }} className={canceled ? 'invoice-sheet no-print' : 'invoice-sheet'}>
        <Stack gap="lg">
          <Group justify="space-between" align="flex-start" wrap="wrap" gap="md">
            <Stack gap={2} maw={360}>
              <Text fw={700} size="xl" c="roast.9">
                {seller.businessName ?? 'Nama usaha'}
              </Text>
              {seller.address && (
                <Text size="sm" style={{ whiteSpace: 'pre-line' }}>
                  {seller.address}
                </Text>
              )}
              {(seller.phone || seller.email) && <Text size="sm">{[seller.phone && `Telp / WA: ${seller.phone}`, seller.email].filter(Boolean).join(' · ')}</Text>}
            </Stack>
            <Stack gap={4} align="flex-end">
              <Title order={1} size="h2" c="roast.9">
                {invoiceTitle(data)}
              </Title>
              <InfoRow label="No. Invoice" value={data.code ?? ''} />
              <InfoRow label="Tanggal" value={dayMonthYear(data.saleDate ?? '')} />
              {data.dueDate && <InfoRow label="Jatuh tempo" value={dayMonthYear(data.dueDate)} />}
              {data.purchaseOrderRef && <InfoRow label="No. PO / Kontrak" value={data.purchaseOrderRef} />}
            </Stack>
          </Group>
          <Divider color="roast.7" size="sm" />
          <Box>
            <Text size="xs" fw={700} tt="uppercase" c="dimmed">
              Ditagihkan kepada
            </Text>
            <Text fw={700}>{data.customerName}</Text>
            <Text size="sm">{data.customerPhone}</Text>
            {data.customerAddress && (
              <Text size="sm" style={{ whiteSpace: 'pre-line' }}>
                {data.customerAddress}
              </Text>
            )}
          </Box>
          <ScrollTable label="Rincian barang" minWidth={480}>
            <Table withTableBorder withColumnBorders verticalSpacing="xs">
              <Table.Thead>
                <Table.Tr>
                  <Table.Th>No</Table.Th>
                  <Table.Th>Deskripsi</Table.Th>
                  <Table.Th ta="right">Jumlah</Table.Th>
                  <Table.Th ta="right">Harga</Table.Th>
                  <Table.Th ta="right">Total (Rp)</Table.Th>
                </Table.Tr>
              </Table.Thead>
              <Table.Tbody>
                {data.lines?.map((line) => (
                  <Table.Tr key={line.lineNo}>
                    <Table.Td>{line.lineNo}</Table.Td>
                    <Table.Td>{line.description}</Table.Td>
                    <Table.Td ta="right">{quantityText(line)}</Table.Td>
                    <Table.Td ta="right" style={{ whiteSpace: 'nowrap' }}>
                      {rupiah.format(line.unitPrice ?? 0)}
                      {line.lineType === 'PACKAGED' ? '' : ' /kg'}
                    </Table.Td>
                    <Table.Td ta="right" style={{ whiteSpace: 'nowrap' }}>
                      {rupiah.format(line.lineAmount ?? 0)}
                    </Table.Td>
                  </Table.Tr>
                ))}
              </Table.Tbody>
            </Table>
          </ScrollTable>
          <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="xl">
            <Stack gap="xs">
              {(seller.bankName || seller.bankAccountNumber) && (
                <Box>
                  <Text fw={700} size="sm">
                    Instruksi pembayaran
                  </Text>
                  <Text size="sm">Transfer ke rekening berikut:</Text>
                  {seller.bankName && <Text size="sm">Bank: {seller.bankName}</Text>}
                  {seller.bankAccountNumber && <Text size="sm">No. rekening: {seller.bankAccountNumber}</Text>}
                  {seller.bankAccountHolder && <Text size="sm">Atas nama: {seller.bankAccountHolder}</Text>}
                </Box>
              )}
              {notes.length > 0 && (
                <Box>
                  <Text fw={700} size="sm">
                    Catatan transaksi
                  </Text>
                  {notes.map((note) => (
                    <Text key={note} size="sm">
                      • {note.trim()}
                    </Text>
                  ))}
                </Box>
              )}
            </Stack>
            <Stack gap={6}>
              <TotalRow label="Subtotal" value={rupiah.format(data.subtotal ?? 0)} />
              {(data.discount ?? 0) > 0 && <TotalRow label={`Diskon (${data.discountReason})`} value={`−${rupiah.format(data.discount ?? 0)}`} />}
              {(data.shippingFee ?? 0) > 0 && <TotalRow label="Ongkir" value={rupiah.format(data.shippingFee ?? 0)} />}
              <Divider color="roast.7" size="sm" />
              <Group justify="space-between">
                <Text fw={700} size="lg">
                  Total tagihan
                </Text>
                <Text fw={700} size="lg">
                  {rupiah.format(data.total ?? 0)}
                </Text>
              </Group>
              {PAID.includes(data.status) && data.paymentMethod && <Text size="sm">Lunas · {PAYMENT_LABELS[data.paymentMethod]}</Text>}
            </Stack>
          </SimpleGrid>
        </Stack>
      </Paper>
      <Group className="no-print">
        {!canceled && <Button onClick={() => window.print()}>Cetak / Simpan PDF</Button>}
        <Button component={Link} to={`/sales/${id}`} variant="light">
          Kembali ke nota
        </Button>
      </Group>
    </Stack>
  );
}

function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <Group gap="sm" wrap="nowrap">
      <Text size="sm" c="dimmed">
        {label}
      </Text>
      <Text size="sm" fw={700}>
        {value}
      </Text>
    </Group>
  );
}

function TotalRow({ label, value }: { label: string; value: string }) {
  return (
    <Group justify="space-between">
      <Text size="sm">{label}</Text>
      <Text size="sm">{value}</Text>
    </Group>
  );
}
