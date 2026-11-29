import { Alert, Anchor, Badge, Box, Card, Group, SimpleGrid, Stack, Text } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { Link, useParams } from 'react-router';
import { api } from '../api/client';
import type { FarmForwardTrace, ForwardTraceSummary, GreenBeanLotNode, PurchaseForwardTrace } from '../api/types';
import { Field } from '../components/Field';
import { DISPOSITION_LABELS, GRADE_LABELS } from '../greenbean/labels';
import { METHOD_LABELS, STATUS_LABELS } from '../processing/labels';
import { ROAST_LEVEL_LABELS } from '../roasting/labels';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, EmptyState } from '../components/States';

export function PurchaseTracePage() {
  const { id = '' } = useParams();
  const trace = useQuery({
    queryKey: ['traceability', 'purchase', id],
    queryFn: () => api<PurchaseForwardTrace>('GET', `/api/v1/traceability/purchases/${id}`),
  });
  if (trace.isPending) return <LoadingState label="Memuat…" />;
  if (trace.error) return <Alert color="red">{trace.error.message}</Alert>;
  const purchase = trace.data.purchase;
  return (
    <Stack>
      <Anchor component={Link} to="/purchases" size="sm">
        ← Purchase
      </Anchor>
      <PageTitle>{`Lacak maju: ${purchase?.supplierName ?? ""}`}</PageTitle>
      <Text size="sm" c="dimmed">
        {purchase?.purchaseDate} · {purchase?.farmName} · {purchase?.varietyName} · {purchase?.totalWeightKg} kg
      </Text>
      <Summary summary={trace.data.summary} />
      <PurchaseTree trace={trace.data} />
    </Stack>
  );
}

export function FarmTracePage() {
  const { id = '' } = useParams();
  const trace = useQuery({
    queryKey: ['traceability', 'farm', id],
    queryFn: () => api<FarmForwardTrace>('GET', `/api/v1/traceability/farms/${id}`),
  });
  if (trace.isPending) return <LoadingState label="Memuat…" />;
  if (trace.error) return <Alert color="red">{trace.error.message}</Alert>;
  return (
    <Stack>
      <Anchor component={Link} to="/master-data" size="sm">
        ← Data master
      </Anchor>
      <PageTitle>{`Lacak maju: ${trace.data.farmName ?? ""}`}</PageTitle>
      <Text size="sm" c="dimmed">
        {trace.data.farmOrigin} · {trace.data.purchases?.length ?? 0} purchase
      </Text>
      <Summary summary={trace.data.summary} />
      {trace.data.purchases?.map((p) => (
        <Card key={p.purchase?.id} withBorder>
          <Text fw={600}>
            {p.purchase?.purchaseDate} · {p.purchase?.supplierName} · {p.purchase?.totalWeightKg} kg
          </Text>
          <PurchaseTree trace={p} />
        </Card>
      ))}
    </Stack>
  );
}

// Totals are measured weights from the server, not yields assumed by the client.
function Summary({ summary }: { summary?: ForwardTraceSummary }) {
  return (
    <SimpleGrid cols={{ base: 2, sm: 4 }}>
      <Field label="Green bean masuk stok">{summary?.greenBeanIntoStockKg ?? 0} kg</Field>
      <Field label="Roasting">{summary?.roastingBatchCount ?? 0} batch</Field>
      <Field label="Roasted coffee">{summary?.roastedOutputKg ?? 0} kg</Field>
      <Field label="Kode roasting">{summary?.roastingBatchCodes?.join(', ') || '—'}</Field>
    </SimpleGrid>
  );
}

function PurchaseTree({ trace }: { trace: PurchaseForwardTrace }) {
  const empty = !trace.cherryLots?.length && !trace.greenBeanLots?.length;
  return (
    <Stack gap="xs" mt="xs">
      {empty && <EmptyState>Belum dialokasikan ke lot. Buat cherry lot atau lot green bean dari halaman Purchase.</EmptyState>}
      {trace.cherryLots?.map((cherry) => (
        <Branch key={cherry.id} title={`Cherry lot ${cherry.lotCode}`} detail={`${cherry.initialWeightKg} kg, sisa ${cherry.remainingWeightKg} kg`}>
          {cherry.processingBatches?.map((batch) => (
            <Branch
              key={batch.id}
              title={`Processing ${batch.batchCode}`}
              detail={`${batch.processingMethod ? METHOD_LABELS[batch.processingMethod] : ''} · ${batch.inputWeightKg} kg · mulai ${batch.startDate}`}
              badge={batch.status && <Badge size="xs" color={STATUS_LABELS[batch.status].color}>{STATUS_LABELS[batch.status].label}</Badge>}
            >
              {batch.greenBeanLot ? <LotBranch lot={batch.greenBeanLot} /> : <Text size="sm" c="dimmed">Belum menjadi green bean</Text>}
            </Branch>
          ))}
        </Branch>
      ))}
      {trace.greenBeanLots?.map((lot) => (
        <LotBranch key={lot.id} lot={lot} />
      ))}
    </Stack>
  );
}

function LotBranch({ lot }: { lot: GreenBeanLotNode }) {
  const grade = lot.grade ? GRADE_LABELS[lot.grade] : undefined;
  return (
    <Branch
      title={
        <Anchor component={Link} to={`/green-bean-lots/${lot.id}`}>
          Lot {lot.lotCode}
        </Anchor>
      }
      detail={`${lot.initialWeightKg} kg, sisa ${lot.remainingWeightKg} kg`}
      badge={grade && <Badge size="xs" color={grade.color}>{grade.label}</Badge>}
    >
      {lot.sortings?.map((s) => (
        <Branch key={s.id} title={`Sortir ${s.sortedDate}`} detail={`${s.inputWeightKg} kg → GOOD ${s.goodWeightKg}, DEFECT ${s.defectWeightKg}, tak terhitung ${s.unaccountedWeightKg} kg`}>
          {s.goodLot && <LotBranch lot={s.goodLot} />}
          {s.defectLot && <LotBranch lot={s.defectLot} />}
        </Branch>
      ))}
      {lot.roastingBatches?.map((r) => (
        <Branch
          key={r.id}
          title={
            <Anchor component={Link} to={`/roasting-batches/${r.id}`}>
              Roasting {r.batchCode}
            </Anchor>
          }
          detail={`${r.roastDate} · ${r.roastLevel ? ROAST_LEVEL_LABELS[r.roastLevel] : ''} · ${r.inputWeightKg} → ${r.outputWeightKg} kg`}
        />
      ))}
      {lot.dispositions?.map((d) => (
        <Branch key={d.id} title={d.dispositionType ? DISPOSITION_LABELS[d.dispositionType] : 'Disposisi'} detail={`${d.dispositionDate} · ${d.weightKg} kg`} />
      ))}
    </Branch>
  );
}

function Branch({ title, detail, badge, children }: { title: ReactNode; detail?: string; badge?: ReactNode; children?: ReactNode }) {
  return (
    <Box pl="sm" style={{ borderLeft: '2px solid var(--mantine-color-gray-6)' }}>
      <Group gap="xs">
        <Text size="sm" fw={600}>
          {title}
        </Text>
        {badge}
      </Group>
      {detail && (
        <Text size="xs" c="dimmed">
          {detail}
        </Text>
      )}
      {children && (
        <Stack gap={6} mt={6}>
          {children}
        </Stack>
      )}
    </Box>
  );
}
