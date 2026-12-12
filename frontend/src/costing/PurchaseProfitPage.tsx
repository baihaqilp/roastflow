import { Anchor, Card, Stack, Text } from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router';
import { api } from '../api/client';
import type { CostStage, GreenBeanGrade, ProcessingStatus, PurchaseCosting, StageCost } from '../api/types';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError } from '../components/States';
import { GRADE_LABELS } from '../greenbean/labels';
import { STATUS_LABELS } from '../processing/labels';
import { rupiah } from '../sales/ProductsPage';
import { PurchaseProfitSummary } from './ProfitPage';

const STAGE_LABELS: Record<CostStage, string> = {
  CHERRY_LOT: 'Cherry lot',
  PROCESSING_BATCH: 'Processing batch',
  GREEN_BEAN_LOT: 'Green bean',
  ROASTED_LOT: 'Roasting',
  PACKAGING_RUN: 'Kemasan',
};

function detailText(stage: StageCost): string | undefined {
  if (!stage.detail) return undefined;
  if (stage.stage === 'GREEN_BEAN_LOT') return GRADE_LABELS[stage.detail as GreenBeanGrade]?.label;
  if (stage.stage === 'PROCESSING_BATCH') return STATUS_LABELS[stage.detail as ProcessingStatus]?.label;
  return stage.detail;
}

function costText(stage: StageCost): string {
  const unit = stage.stage === 'PACKAGING_RUN' ? 'pcs' : 'kg';
  const parts: string[] = [];
  if (stage.quantity != null) parts.push(`${stage.quantity} ${unit}`);
  if ((stage.addedCost ?? 0) > 0) {
    parts.push(
      stage.stage === 'PACKAGING_RUN' ? `kemasan ${rupiah.format(stage.addedCost ?? 0)}/pcs` : `biaya ${rupiah.format(stage.addedCost ?? 0)}`,
    );
  }
  parts.push(stage.costPerUnit != null ? `modal ${rupiah.format(stage.costPerUnit)}/${unit}` : 'belum ada hasil');
  return parts.join(' · ');
}

export function PurchaseProfitPage() {
  const { id = '' } = useParams();
  const costing = useQuery({
    queryKey: ['costing', 'purchase', id],
    queryFn: () => api<PurchaseCosting>('GET', `/api/v1/costing/purchases/${id}`),
  });

  return (
    <Stack>
      <Anchor component={Link} to="/profit" size="sm">
        ← Laba
      </Anchor>
      <PageTitle>Modal per tahap</PageTitle>
      {costing.isPending && <LoadingState label="Menghitung modal…" />}
      {costing.error && <QueryError error={costing.error} onRetry={() => void costing.refetch()} />}
      {costing.data?.purchase && (
        <Card withBorder>
          <PurchaseProfitSummary purchase={costing.data.purchase} />
        </Card>
      )}
      {costing.data && (
        <Card withBorder>
          <Stack gap="xs">
            <Text size="sm" c="dimmed">
              Modal per kg naik di setiap susut. DEFECT bermodal 0 karena GOOD menanggung seluruh biaya sortir.
            </Text>
            {costing.data.stages?.length === 0 && <Text size="sm">Purchase ini belum dialokasikan ke lot mana pun.</Text>}
            <Stack component="ul" gap="xs" p={0} m={0} style={{ listStyle: 'none' }}>
              {costing.data.stages?.map((stage) => {
                const detail = detailText(stage);
                return (
                  <li key={`${stage.stage}:${stage.id}`} style={{ paddingLeft: `${(stage.depth ?? 0) * 12}px` }}>
                    <Text size="sm" fw={600}>
                      {stage.stage ? STAGE_LABELS[stage.stage] : ''} {stage.code}
                      {detail ? ` · ${detail}` : ''}
                    </Text>
                    <Text size="sm">{costText(stage)}</Text>
                  </li>
                );
              })}
            </Stack>
          </Stack>
        </Card>
      )}
      <Anchor component={Link} to={`/traceability/purchases/${id}`} size="sm">
        Lihat asal-usul lengkap purchase ini
      </Anchor>
    </Stack>
  );
}
