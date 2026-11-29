import { Button, Card, Code, Group, List, Stack, Text, TextInput } from '@mantine/core';
import { useDebouncedValue } from '@mantine/hooks';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { api, errorMessage } from '../api/client';
import type { CodeFormat, CodeFormatPreview, CodeType } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError } from '../components/States';

const formatsKey = ['code-formats'];

export const CODE_TYPE_LABELS: Record<CodeType, string> = {
  CHERRY_LOT: 'Cherry lot',
  PROCESSING_BATCH: 'Processing batch',
  GREEN_BEAN_LOT: 'Green bean lot',
  SORTED_GOOD: 'Hasil sortir GOOD',
  SORTED_DEFECT: 'Hasil sortir DEFECT',
  ROASTING_BATCH: 'Roasting batch',
  PACKAGING_RUN: 'Pengemasan',
  SALE: 'Nomor nota',
};

export function CodeFormatsPage() {
  const formats = useQuery({ queryKey: formatsKey, queryFn: () => api<CodeFormat[]>('GET', '/api/v1/code-formats') });

  return (
    <Stack>
      <PageTitle>Format kode</PageTitle>
      <Text size="sm" c="dimmed">
        Kode dipakai saat kolom kode di form dikosongkan. Kode yang diketik manual tetap boleh dan selalu dicek tidak dobel.
      </Text>
      <Card withBorder>
        <Text fw={600} size="sm" mb="xs">
          Penanda yang bisa dipakai
        </Text>
        <List size="sm" spacing={4}>
          <List.Item>
            <Code>{'{YYYY}'}</Code> tahun, <Code>{'{YY}'}</Code> dua digit tahun, <Code>{'{MM}'}</Code> bulan, <Code>{'{DD}'}</Code> tanggal kejadian
          </List.Item>
          <List.Item>
            <Code>{'{SEQ:4}'}</Code> nomor urut minimal 4 digit; mulai dari 1 lagi setiap tahun (hasil sortir: per lot induk)
          </List.Item>
          <List.Item>
            <Code>{'{METHOD}'}</Code> metode proses NAT/HON/WAS/ANA (processing batch, green bean lot)
          </List.Item>
          <List.Item>
            <Code>{'{PARENT}'}</Code> kode lot yang disortir (hasil sortir, wajib)
          </List.Item>
        </List>
        <Text size="sm" c="dimmed" mt="xs">
          Selain penanda, hanya huruf, angka, dan - _ / . yang boleh dipakai.
        </Text>
      </Card>
      {formats.isPending && <LoadingState label="Memuat format kode…" />}
      {formats.error && <QueryError error={formats.error} onRetry={() => void formats.refetch()} />}
      {formats.data?.map((format) => <CodeFormatCard key={format.codeType} format={format} />)}
    </Stack>
  );
}

function CodeFormatCard({ format }: { format: CodeFormat }) {
  const type = format.codeType as CodeType;
  const [pattern, setPattern] = useState(format.pattern ?? '');
  const [debounced] = useDebouncedValue(pattern, 300);
  const changed = pattern !== format.pattern;
  const preview = useQuery({
    queryKey: [...formatsKey, 'preview', type, debounced],
    queryFn: () => api<CodeFormatPreview>('POST', `/api/v1/code-formats/${type}/preview`, { pattern: debounced }),
    enabled: changed && debounced.trim() !== '',
    retry: false,
  });
  const save = useApiMutation((request: { pattern: string }) => api<CodeFormat>('PUT', `/api/v1/code-formats/${type}`, request), {
    invalidate: [formatsKey],
    success: (saved) => `Format ${CODE_TYPE_LABELS[type]} disimpan; berikutnya ${saved.nextExample}`,
  });

  const settled = debounced === pattern;
  const example = changed ? (settled && preview.data ? preview.data.nextExample : null) : format.nextExample;
  const problem = save.error ? errorMessage(save.error) : changed && settled && preview.error ? errorMessage(preview.error) : null;

  return (
    <Card withBorder>
      <form
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate({ pattern });
        }}
      >
        <Stack gap="xs">
          <TextInput
            label={CODE_TYPE_LABELS[type]}
            value={pattern}
            maxLength={100}
            onChange={(event) => {
              setPattern(event.currentTarget.value);
              save.reset();
            }}
            error={problem}
            description={example ? `Kode berikutnya: ${example}` : changed ? 'Memeriksa format…' : undefined}
            autoCapitalize="characters"
            autoCorrect="off"
            spellCheck={false}
          />
          <Group justify="flex-end">
            <Button type="submit" size="xs" disabled={!changed || !example} loading={save.isPending}>
              Simpan
            </Button>
          </Group>
        </Stack>
      </form>
    </Card>
  );
}
