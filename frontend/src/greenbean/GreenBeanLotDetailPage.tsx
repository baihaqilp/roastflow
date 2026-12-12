import { Alert, Anchor, Badge, Button, Card, Group, Modal, Select, SimpleGrid, Stack, Table, Text, TextInput, Textarea } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router';
import { api, errorMessage } from '../api/client';
import type { AdjustmentReason, DisposeGreenBeanRequest, DispositionType, GreenBeanLot, RecordWeighingRequest, SortGreenBeanLotRequest } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { Field } from '../components/Field';
import { WeightInput } from '../components/WeightInput';
import { today } from '../dates';
import { METHOD_LABELS } from '../processing/labels';
import { ADJUSTMENT_REASON_LABELS } from '../roasting/labels';
import { lotActions, unaccountedKg, type LotAction } from './greenBeanRules';
import { DISPOSITION_LABELS, GRADE_LABELS } from './labels';
import { greenBeanKeys, useDispositions, useGreenBeanLot, useGreenBeanWeighings, useSortings } from './queries';
import { PageTitle } from '../components/PageTitle';
import { EmptyState, LoadingState, QueryError } from '../components/States';
import { ScrollTable } from '../components/ScrollTable';

const ACTION_LABELS: Record<LotAction['kind'], string> = { sort: 'Sortir', dispose: 'Bagikan / jual', weigh: 'Timbang ulang' };

export function GreenBeanLotDetailPage() {
  const { id = '' } = useParams();
  const lot = useGreenBeanLot(id);
  const sortings = useSortings(id);
  const weighings = useGreenBeanWeighings(id);
  const dispositions = useDispositions(id, lot.data?.grade === 'DEFECT');
  const [action, setAction] = useState<LotAction['kind'] | null>(null);

  if (lot.isPending) return <LoadingState label="Memuat…" />;
  if (lot.error) return <Alert color="red">{lot.error.message}</Alert>;
  const data = lot.data;
  const actions = lotActions(data, today());
  const grade = data.grade ? GRADE_LABELS[data.grade] : undefined;

  return (
    <Stack>
      <Anchor component={Link} to="/green-bean-lots" size="sm">
        ← Semua lot
      </Anchor>
      <Group justify="space-between">
        <PageTitle>{data.lotCode ?? ''}</PageTitle>
        <Group gap="xs">
          {grade && <Badge color={grade.color}>{grade.label}</Badge>}
          <Badge variant="light" color={data.status === 'AVAILABLE' ? 'blue' : 'gray'}>
            {data.status === 'AVAILABLE' ? 'Ada stok' : 'Habis'}
          </Badge>
        </Group>
      </Group>

      <SimpleGrid cols={{ base: 2, sm: 4 }}>
        <Field label="Metode">{data.processingMethod && METHOD_LABELS[data.processingMethod]}</Field>
        <Field label="Sisa / awal">{`${data.remainingWeightKg} / ${data.initialWeightKg} kg`}</Field>
        <Field label="Hulling">{data.hullingDate ?? '—'}</Field>
        <Field label="Resting sampai">{data.restingEndDate}</Field>
      </SimpleGrid>

      {actions.length > 0 && (
        <Group>
          {actions.map((a) => (
            <Button key={a.kind} variant={a.kind === 'weigh' ? 'light' : 'filled'} disabled={a.kind === 'sort' && !a.ready} onClick={() => setAction(a.kind)}>
              {ACTION_LABELS[a.kind]}
            </Button>
          ))}
          {actions.some((a) => a.kind === 'sort' && !a.ready) && (
            <Text size="sm" c="dimmed">
              Sortir setelah resting selesai ({data.restingEndDate}).
            </Text>
          )}
        </Group>
      )}

      {(sortings.data?.length ?? 0) > 0 && (
        <Card withBorder>
          <Text fw={600} mb="xs">
            Hasil sortir
          </Text>
          {sortings.data?.map((s) => (
            <Text key={s.id} size="sm">
              {s.sortedDate}: {s.inputWeightKg} kg → GOOD {s.goodWeightKg} kg
              {s.goodLotId && (
                <>
                  {' '}
                  (<Anchor component={Link} to={`/green-bean-lots/${s.goodLotId}`}>lihat lot GOOD</Anchor>)
                </>
              )}
              , DEFECT {s.defectWeightKg} kg
              {s.defectLotId && (
                <>
                  {' '}
                  (<Anchor component={Link} to={`/green-bean-lots/${s.defectLotId}`}>lihat lot DEFECT</Anchor>)
                </>
              )}
              , tak terhitung {s.unaccountedWeightKg} kg
            </Text>
          ))}
        </Card>
      )}

      {data.grade === 'DEFECT' && (
        <Card withBorder>
          <Text fw={600}>Riwayat disposisi</Text>
          <Text size="sm" c="dimmed" mb="xs">
            Untuk menjual reject dengan nota, atur harga curahnya di Produk & harga lalu jual di Kasir. Disposisi di sini untuk reject yang
            dibagikan atau dijual tanpa nota.
          </Text>
          {dispositions.isPending && <LoadingState label="Memuat riwayat disposisi…" />}
          {dispositions.error && <QueryError error={dispositions.error} onRetry={() => void dispositions.refetch()} />}
          {dispositions.data?.length === 0 && <EmptyState>Belum ada yang dibagikan atau dijual dari lot ini.</EmptyState>}
          {(dispositions.data?.length ?? 0) > 0 && (
            <ScrollTable label="Riwayat disposisi" minWidth={420}>
              <Table>
                <Table.Thead>
                  <Table.Tr>
                    <Table.Th>Tanggal</Table.Th>
                    <Table.Th>Jenis</Table.Th>
                    <Table.Th>Berat</Table.Th>
                    <Table.Th>Catatan</Table.Th>
                  </Table.Tr>
                </Table.Thead>
                <Table.Tbody>
                  {dispositions.data?.map((d) => (
                    <Table.Tr key={d.id}>
                      <Table.Td>{d.dispositionDate}</Table.Td>
                      <Table.Td>{d.dispositionType && DISPOSITION_LABELS[d.dispositionType]}</Table.Td>
                      <Table.Td>{d.weightKg} kg</Table.Td>
                      <Table.Td>{d.notes ?? '—'}</Table.Td>
                    </Table.Tr>
                  ))}
                </Table.Tbody>
              </Table>
            </ScrollTable>
          )}
        </Card>
      )}

      {(weighings.data?.length ?? 0) > 0 && (
        <Card withBorder>
          <Text fw={600} mb="xs">
            Penimbangan ulang
          </Text>
          <ScrollTable label="Penimbangan ulang" minWidth={420}>
          <Table>
            <Table.Tbody>
              {weighings.data?.map((w) => (
                <Table.Tr key={w.id}>
                  <Table.Td>{w.weighedDate}</Table.Td>
                  <Table.Td>{`${w.recordedWeightKg} → ${w.measuredWeightKg} kg (${w.differenceKg} kg)`}</Table.Td>
                  <Table.Td>{w.reason && ADJUSTMENT_REASON_LABELS[w.reason]}</Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
          </ScrollTable>
        </Card>
      )}

      {action && <ActionModal lot={data} action={action} onClose={() => setAction(null)} />}
    </Stack>
  );
}

function ActionModal({ lot, action, onClose }: { lot: GreenBeanLot; action: LotAction['kind']; onClose: () => void }) {
  const narrow = useMediaQuery('(max-width: 600px)');
  return (
    <Modal opened onClose={onClose} title={`${ACTION_LABELS[action]} ${lot.lotCode}`} fullScreen={narrow}>
      {action === 'sort' && <SortForm lot={lot} onDone={onClose} />}
      {action === 'dispose' && <DisposeForm lot={lot} onDone={onClose} />}
      {action === 'weigh' && <WeighForm lot={lot} onDone={onClose} />}
    </Modal>
  );
}

function SortForm({ lot, onDone }: { lot: GreenBeanLot; onDone: () => void }) {
  const [form, setForm] = useState<Partial<SortGreenBeanLotRequest>>({ sortedDate: today() });
  const sort = useApiMutation((request: SortGreenBeanLotRequest) => api('POST', `/api/v1/green-bean-lots/${lot.id}/sortings`, request), {
    invalidate: [greenBeanKeys.all],
    success: () => 'Sortir tersimpan',
    onSuccess: onDone,
  });
  const rest = unaccountedKg(form.inputWeightKg, form.goodWeightKg, form.defectWeightKg);

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    sort.mutate(form as SortGreenBeanLotRequest);
  }

  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {sort.error && <Alert color="red">{errorMessage(sort.error)}</Alert>}
        <TextInput type="date" label="Tanggal sortir" min={lot.restingEndDate} max={today()} value={form.sortedDate ?? ''} onChange={(e) => setForm({ ...form, sortedDate: e.currentTarget.value })} required />
        <WeightInput label="Green bean yang disortir (kg)" description={`Sisa lot ${lot.remainingWeightKg} kg; boleh sebagian`} min={0.001} max={lot.remainingWeightKg} onChange={(kg) => setForm({ ...form, inputWeightKg: kg })} required />
        <WeightInput label="GOOD (kg)" min={0} onChange={(kg) => setForm({ ...form, goodWeightKg: kg })} required />
        {(form.goodWeightKg ?? 0) > 0 && (
          <TextInput label="Kode lot GOOD" description="Kosongkan untuk dibuat otomatis dari kode lot ini" maxLength={50} value={form.goodLotCode ?? ''} onChange={(e) => setForm({ ...form, goodLotCode: e.currentTarget.value })} />
        )}
        <WeightInput label="DEFECT (kg)" min={0} onChange={(kg) => setForm({ ...form, defectWeightKg: kg })} required />
        {(form.defectWeightKg ?? 0) > 0 && (
          <TextInput label="Kode lot DEFECT" description="Kosongkan untuk dibuat otomatis dari kode lot ini" maxLength={50} value={form.defectLotCode ?? ''} onChange={(e) => setForm({ ...form, defectLotCode: e.currentTarget.value })} />
        )}
        {rest !== null && (
          <Text size="sm" c={rest < 0 ? 'red' : 'dimmed'}>
            {rest < 0 ? `GOOD + DEFECT melebihi input sebesar ${-rest} kg` : `Tak terhitung (debu, kulit ari): ${rest} kg`}
          </Text>
        )}
        <Textarea label="Catatan (opsional)" maxLength={500} value={form.notes ?? ''} onChange={(e) => setForm({ ...form, notes: e.currentTarget.value || undefined })} />
        <Button type="submit" loading={sort.isPending} disabled={rest !== null && rest < 0}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}

function DisposeForm({ lot, onDone }: { lot: GreenBeanLot; onDone: () => void }) {
  const [form, setForm] = useState<Partial<DisposeGreenBeanRequest>>({ dispositionDate: today() });
  const dispose = useApiMutation((request: DisposeGreenBeanRequest) => api('POST', `/api/v1/green-bean-lots/${lot.id}/dispositions`, request), {
    invalidate: [greenBeanKeys.all],
    success: () => 'Disposisi tersimpan',
    onSuccess: onDone,
  });
  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    dispose.mutate(form as DisposeGreenBeanRequest);
  }
  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {dispose.error && <Alert color="red">{errorMessage(dispose.error)}</Alert>}
        <Select
          label="Jenis"
          data={Object.entries(DISPOSITION_LABELS).map(([value, label]) => ({ value, label }))}
          value={form.dispositionType ?? null}
          onChange={(value) => setForm({ ...form, dispositionType: (value as DispositionType) ?? undefined })}
          required
        />
        <TextInput type="date" label="Tanggal" max={today()} value={form.dispositionDate ?? ''} onChange={(e) => setForm({ ...form, dispositionDate: e.currentTarget.value })} required />
        <WeightInput label="Berat (kg)" min={0.001} max={lot.remainingWeightKg} onChange={(kg) => setForm({ ...form, weightKg: kg })} required />
        <Textarea label="Catatan (opsional)" placeholder="Kepada siapa, harga bila dijual" maxLength={500} value={form.notes ?? ''} onChange={(e) => setForm({ ...form, notes: e.currentTarget.value || undefined })} />
        <Button type="submit" loading={dispose.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}

function WeighForm({ lot, onDone }: { lot: GreenBeanLot; onDone: () => void }) {
  const [form, setForm] = useState<Partial<RecordWeighingRequest>>({ weighedDate: today() });
  const weigh = useApiMutation((request: RecordWeighingRequest) => api('POST', `/api/v1/green-bean-lots/${lot.id}/weighings`, request), {
    invalidate: [greenBeanKeys.all],
    success: () => 'Penimbangan tersimpan',
    onSuccess: onDone,
  });
  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    weigh.mutate(form as RecordWeighingRequest);
  }
  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        <Text size="sm" c="dimmed">
          Tercatat sekarang: {lot.remainingWeightKg} kg. Selisihnya dicatat sebagai koreksi stok, bukan menimpa riwayat.
        </Text>
        {weigh.error && <Alert color="red">{errorMessage(weigh.error)}</Alert>}
        <TextInput type="date" label="Tanggal timbang" max={today()} value={form.weighedDate ?? ''} onChange={(e) => setForm({ ...form, weighedDate: e.currentTarget.value })} required />
        <WeightInput label="Berat hasil timbang (kg)" min={0} max={lot.initialWeightKg} onChange={(kg) => setForm({ ...form, measuredWeightKg: kg })} required />
        <Select
          label="Alasan"
          data={Object.entries(ADJUSTMENT_REASON_LABELS).map(([value, label]) => ({ value, label }))}
          value={form.reason ?? null}
          onChange={(value) => setForm({ ...form, reason: (value as AdjustmentReason) ?? undefined })}
          required
        />
        <Textarea label="Catatan (opsional)" maxLength={500} value={form.notes ?? ''} onChange={(e) => setForm({ ...form, notes: e.currentTarget.value || undefined })} />
        <Button type="submit" loading={weigh.isPending}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}
