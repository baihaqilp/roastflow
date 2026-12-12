import { ActionIcon, Alert, Button, Card, Group, NumberInput, Select, Stack, Table, Text, TextInput } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { api, errorMessage } from '../api/client';
import type { CostCategory, CostEntry, CostTargetType, CreateCostEntryRequest } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { hasAnyRole, useSession } from '../auth/useSession';
import { ScrollTable } from '../components/ScrollTable';
import { rupiah } from '../sales/ProductsPage';

export const COST_CATEGORY_LABELS: Record<CostCategory, string> = { LABOR: 'Upah', ENERGY: 'Bahan bakar / listrik', OTHER: 'Lainnya' };

// Batch pages are shared with operators; the costs, and the request for them, exist only for the owner (ADR-033).
export function CostEntriesCard({ targetType, targetId }: { targetType: CostTargetType; targetId: string }) {
  const session = useSession();
  if (!hasAnyRole(session, 'OWNER')) return null;
  return <OwnerCostEntries targetType={targetType} targetId={targetId} />;
}

function OwnerCostEntries({ targetType, targetId }: { targetType: CostTargetType; targetId: string }) {
  const key = ['costing', 'entries', targetType, targetId];
  const entries = useQuery({ queryKey: key, queryFn: () => api<CostEntry[]>('GET', `/api/v1/costing/entries?targetType=${targetType}&targetId=${targetId}`) });
  const [form, setForm] = useState<{ category: CostCategory; amount?: number; notes: string }>({ category: 'LABOR', notes: '' });
  const [formKey, setFormKey] = useState(0);
  const add = useApiMutation((request: CreateCostEntryRequest) => api<CostEntry>('POST', '/api/v1/costing/entries', request), {
    invalidate: [key, ['costing']],
    success: (entry) => `Biaya ${rupiah.format(entry.amount ?? 0)} dicatat`,
    onSuccess: () => {
      setForm({ category: form.category, notes: '' });
      setFormKey(formKey + 1);
    },
  });
  const remove = useApiMutation((id: string) => api<void>('DELETE', `/api/v1/costing/entries/${id}`), {
    invalidate: [key, ['costing']],
    success: () => 'Biaya dihapus',
  });
  const total = (entries.data ?? []).reduce((sum, entry) => sum + (entry.amount ?? 0), 0);

  return (
    <Card withBorder>
      <Stack gap="sm">
        <Group justify="space-between">
          <Text fw={600}>Biaya batch</Text>
          <Text size="sm">Total {rupiah.format(total)}</Text>
        </Group>
        <Text size="sm" c="dimmed">
          Upah, gas, listrik, dan lainnya. Masuk ke modal hasil batch ini; boleh diisi belakangan, laporan ikut berubah.
        </Text>
        {entries.error && <Alert color="red">{errorMessage(entries.error)}</Alert>}
        {(entries.data?.length ?? 0) > 0 && (
          <ScrollTable label="Biaya batch" minWidth={420}>
            <Table>
              <Table.Thead>
                <Table.Tr>
                  <Table.Th>Kategori</Table.Th>
                  <Table.Th>Jumlah</Table.Th>
                  <Table.Th>Catatan</Table.Th>
                  <Table.Th />
                </Table.Tr>
              </Table.Thead>
              <Table.Tbody>
                {entries.data?.map((entry) => (
                  <Table.Tr key={entry.id}>
                    <Table.Td>{entry.category && COST_CATEGORY_LABELS[entry.category]}</Table.Td>
                    <Table.Td>{rupiah.format(entry.amount ?? 0)}</Table.Td>
                    <Table.Td>{entry.notes ?? '—'}</Table.Td>
                    <Table.Td>
                      <ActionIcon variant="light" color="red" aria-label={`Hapus biaya ${rupiah.format(entry.amount ?? 0)}`} onClick={() => remove.mutate(entry.id ?? '')}>
                        ×
                      </ActionIcon>
                    </Table.Td>
                  </Table.Tr>
                ))}
              </Table.Tbody>
            </Table>
          </ScrollTable>
        )}
        {add.error && <Alert color="red">{errorMessage(add.error)}</Alert>}
        <form
          key={formKey}
          onSubmit={(event) => {
            event.preventDefault();
            if (form.amount !== undefined) add.mutate({ targetType, targetId, category: form.category, amount: form.amount, notes: form.notes.trim() || undefined });
          }}
        >
          <Group align="flex-end" wrap="wrap">
            <Select
              label="Kategori"
              data={Object.entries(COST_CATEGORY_LABELS).map(([value, label]) => ({ value, label }))}
              value={form.category}
              onChange={(value) => value && setForm({ ...form, category: value as CostCategory })}
              allowDeselect={false}
            />
            <NumberInput
              label="Jumlah (Rp)"
              min={0.01}
              decimalScale={2}
              thousandSeparator="."
              decimalSeparator=","
              onChange={(value) => setForm({ ...form, amount: typeof value === 'number' ? value : undefined })}
              required
            />
            <TextInput label="Catatan (opsional)" maxLength={500} value={form.notes} onChange={(e) => setForm({ ...form, notes: e.currentTarget.value })} />
            <Button type="submit" loading={add.isPending}>
              Tambah biaya
            </Button>
          </Group>
        </form>
      </Stack>
    </Card>
  );
}
