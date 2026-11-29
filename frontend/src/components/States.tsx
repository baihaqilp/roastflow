import { Alert, Button, Group, Loader, Text } from '@mantine/core';
import type { ReactNode } from 'react';
import { errorMessage } from '../api/client';

export function LoadingState({ label }: { label: string }) {
  return (
    <Group gap="xs" role="status">
      <Loader size="sm" />
      <Text size="sm" c="dimmed">
        {label}
      </Text>
    </Group>
  );
}

export function QueryError({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  return (
    <Alert color="red" title="Gagal memuat">
      <Text size="sm">{errorMessage(error)}</Text>
      <Button size="xs" variant="white" color="red.9" mt="xs" onClick={onRetry}>
        Coba lagi
      </Button>
    </Alert>
  );
}

// Says why the list is empty and what fills it, instead of a bare "no data".
export function EmptyState({ children }: { children: ReactNode }) {
  return (
    <Text size="sm" c="dimmed">
      {children}
    </Text>
  );
}
