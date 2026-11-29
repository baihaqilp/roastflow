import { Alert, Anchor, Badge, Button, Card, Group, Loader, Modal, NumberInput, SimpleGrid, Stack, Text, TextInput, Textarea, Timeline, Title } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent, type ReactNode } from 'react';
import { Link, useParams } from 'react-router';
import { ApiError, api } from '../api/client';
import type {
  CancelProcessingBatchRequest,
  CompleteProcessingBatchRequest,
  ProcessingBatch,
  ProcessingStepType,
  RecordProcessingStepRequest,
  StartDryingRequest,
} from '../api/types';
import { today } from '../dates';
import { METHOD_LABELS, STATUS_LABELS, STEP_LABELS } from './labels';
import { nextActions, type BatchAction } from './nextActions';
import { processingKeys, useProcessingBatch, useProcessingMethods, useProcessingSteps } from './queries';

export function ProcessingBatchDetailPage() {
  const { id = '' } = useParams();
  const batch = useProcessingBatch(id);
  const steps = useProcessingSteps(id);
  const methods = useProcessingMethods();
  const [action, setAction] = useState<BatchAction | null>(null);

  if (batch.isPending || steps.isPending || methods.isPending) return <Loader />;
  const error = batch.error ?? steps.error ?? methods.error;
  if (error) return <Alert color="red">{error.message}</Alert>;

  const data = batch.data!;
  const plan = methods.data?.find((m) => m.method === data.processingMethod)?.stepsBeforeDrying ?? [];
  const recorded = (steps.data ?? []).flatMap((step) => (step.stepType ? [step.stepType] : []));
  const actions = data.status ? nextActions(data.status, recorded, plan) : [];
  const status = data.status ? STATUS_LABELS[data.status] : undefined;

  return (
    <Stack>
      <Anchor component={Link} to="/processing-batches" size="sm">
        ← Semua batch
      </Anchor>
      <Group justify="space-between">
        <Title order={3}>{data.batchCode}</Title>
        {status && <Badge color={status.color}>{status.label}</Badge>}
      </Group>

      <SimpleGrid cols={{ base: 2, sm: 4 }}>
        <Field label="Metode">{data.processingMethod && METHOD_LABELS[data.processingMethod]}</Field>
        <Field label="Cherry masuk">{data.inputWeightKg} kg</Field>
        <Field label="Mulai">{data.startDate}</Field>
        <Field label="Mulai jemur">{data.dryingStartDate ?? '—'}</Field>
        <Field label="Selesai jemur">{data.dryingEndDate ?? '—'}</Field>
        <Field label="Green bean">{data.outputGreenBeanKg != null ? `${data.outputGreenBeanKg} kg` : '—'}</Field>
        {data.canceledDate && <Field label="Dibatalkan">{`${data.canceledDate}: ${data.cancellationReason ?? ''}`}</Field>}
      </SimpleGrid>

      <Card withBorder>
        <Text fw={600} mb="sm">
          Tahap sebelum jemur
        </Text>
        <Timeline active={recorded.length - 1} bulletSize={18}>
          {plan.map((stepType, index) => {
            const step = steps.data?.[index];
            return (
              <Timeline.Item key={stepType} title={STEP_LABELS[stepType]}>
                <Text size="sm" c="dimmed">
                  {step
                    ? `${step.startDate}${step.endDate ? ` – ${step.endDate}` : ''}${step.weightKg != null ? ` · ${step.weightKg} kg` : ''}`
                    : 'Belum dicatat'}
                </Text>
              </Timeline.Item>
            );
          })}
        </Timeline>
      </Card>

      {actions.length > 0 && (
        <Group>
          {actions.map((a) => (
            <Button key={a.kind} color={a.kind === 'cancel' ? 'red' : undefined} variant={a.kind === 'cancel' ? 'light' : 'filled'} onClick={() => setAction(a)}>
              {actionLabel(a)}
            </Button>
          ))}
        </Group>
      )}

      {action && <ActionModal batch={data} action={action} onClose={() => setAction(null)} />}
    </Stack>
  );
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <Stack gap={0}>
      <Text size="xs" c="dimmed">
        {label}
      </Text>
      <Text>{children}</Text>
    </Stack>
  );
}

function actionLabel(action: BatchAction): string {
  switch (action.kind) {
    case 'start':
      return 'Mulai proses';
    case 'recordStep':
      return `Catat ${STEP_LABELS[action.stepType].toLowerCase()}`;
    case 'startDrying':
      return 'Mulai jemur';
    case 'complete':
      return 'Selesai (jadi green bean)';
    case 'cancel':
      return 'Batalkan';
  }
}

function actionRequest(batchId: string, action: BatchAction, body: unknown): Promise<unknown> {
  const base = `/api/v1/processing-batches/${batchId}`;
  switch (action.kind) {
    case 'start':
      return api('POST', `${base}/start`);
    case 'recordStep':
      return api('POST', `${base}/steps`, body);
    case 'startDrying':
      return api('POST', `${base}/start-drying`, body);
    case 'complete':
      return api('POST', `${base}/complete`, body);
    case 'cancel':
      return api('POST', `${base}/cancel`, body);
  }
}

function ActionModal({ batch, action, onClose }: { batch: ProcessingBatch; action: BatchAction; onClose: () => void }) {
  const queryClient = useQueryClient();
  const narrow = useMediaQuery('(max-width: 600px)');
  const [body, setBody] = useState<Record<string, unknown>>(() => initialBody(action));

  const mutation = useMutation({
    mutationFn: () => actionRequest(batch.id ?? '', action, action.kind === 'start' ? undefined : body),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: processingKeys.all });
      notifications.show({ color: 'green', message: `${actionLabel(action)}: tersimpan` });
      onClose();
    },
  });

  const set = (key: string, value: unknown) => setBody({ ...body, [key]: value });
  const text = (key: string) => (body[key] as string | undefined) ?? '';

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    mutation.mutate();
  }

  return (
    <Modal opened onClose={onClose} title={actionLabel(action)} fullScreen={narrow}>
      <form onSubmit={handleSubmit}>
        <Stack>
          {mutation.error && <Alert color="red">{mutation.error instanceof ApiError ? mutation.error.message : 'Gagal menyimpan'}</Alert>}
          {action.kind === 'start' && <Text>Mulai proses batch {batch.batchCode}?</Text>}
          {action.kind === 'recordStep' && (
            <>
              <DateField label="Tanggal mulai" value={text('startDate')} onChange={(v) => set('startDate', v)} required />
              <DateField label="Tanggal selesai (opsional)" value={text('endDate')} onChange={(v) => set('endDate', v || undefined)} />
              <WeightField label="Berat setelah tahap ini (kg, opsional)" value={body.weightKg} onChange={(v) => set('weightKg', v)} />
              <Textarea label="Catatan" maxLength={500} value={text('notes')} onChange={(e) => set('notes', e.currentTarget.value || undefined)} />
            </>
          )}
          {action.kind === 'startDrying' && (
            <DateField label="Tanggal mulai jemur" value={text('dryingStartDate')} onChange={(v) => set('dryingStartDate', v)} required />
          )}
          {action.kind === 'complete' && (
            <>
              <WeightField label="Green bean hasil (kg)" value={body.outputGreenBeanKg} onChange={(v) => set('outputGreenBeanKg', v)} required />
              <DateField label="Tanggal selesai jemur" value={text('dryingEndDate')} onChange={(v) => set('dryingEndDate', v)} required />
              <DateField label="Tanggal hulling" value={text('hullingDate')} onChange={(v) => set('hullingDate', v)} required />
              <TextInput label="Kode lot green bean" maxLength={50} value={text('greenBeanLotCode')} onChange={(e) => set('greenBeanLotCode', e.currentTarget.value)} required />
            </>
          )}
          {action.kind === 'cancel' && (
            <>
              <DateField label="Tanggal batal" value={text('canceledDate')} onChange={(v) => set('canceledDate', v)} required />
              <Textarea label="Alasan" maxLength={500} value={text('reason')} onChange={(e) => set('reason', e.currentTarget.value)} required />
            </>
          )}
          <Button type="submit" loading={mutation.isPending} color={action.kind === 'cancel' ? 'red' : undefined}>
            Simpan
          </Button>
        </Stack>
      </form>
    </Modal>
  );
}

// Dates start at today but stay visible and editable: the operator records when the event really happened.
function initialBody(action: BatchAction): Record<string, unknown> {
  switch (action.kind) {
    case 'start':
      return {};
    case 'recordStep':
      return { stepType: action.stepType, startDate: today() } satisfies Partial<RecordProcessingStepRequest> & { stepType: ProcessingStepType };
    case 'startDrying':
      return { dryingStartDate: today() } satisfies StartDryingRequest;
    case 'complete':
      return { dryingEndDate: today(), hullingDate: today() } satisfies Partial<CompleteProcessingBatchRequest>;
    case 'cancel':
      return { canceledDate: today() } satisfies Partial<CancelProcessingBatchRequest>;
  }
}

function DateField(props: { label: string; value: string; onChange: (value: string) => void; required?: boolean }) {
  return <TextInput type="date" label={props.label} value={props.value} onChange={(e) => props.onChange(e.currentTarget.value)} required={props.required} max={today()} />;
}

function WeightField(props: { label: string; value: unknown; onChange: (value: number | undefined) => void; required?: boolean }) {
  return (
    <NumberInput
      label={props.label}
      decimalScale={3}
      min={0.001}
      value={typeof props.value === 'number' ? props.value : ''}
      onChange={(value) => props.onChange(typeof value === 'number' ? value : undefined)}
      required={props.required}
    />
  );
}
