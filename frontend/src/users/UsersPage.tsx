import { Alert, Badge, Button, Card, Group, Modal, PasswordInput, Select, Stack, Text, TextInput } from '@mantine/core';
import { useMediaQuery } from '@mantine/hooks';
import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import type { CreateUserRequest, Page, SetPasswordRequest, User } from '../api/types';
import { useApiMutation } from '../api/useApiMutation';
import { passwordProblem } from './passwordPolicy';
import { PageTitle } from '../components/PageTitle';
import { LoadingState, QueryError } from '../components/States';

const ROLE_LABELS = { OWNER: 'Pemilik', PROCESSING_OPERATOR: 'Operator processing', ROASTING_OPERATOR: 'Operator roasting', CASHIER: 'Kasir' } as const;
const usersKey = ['users'];

export function UsersPage() {
  const narrow = useMediaQuery('(max-width: 600px)');
  const [creating, setCreating] = useState(false);
  const [resetting, setResetting] = useState<User | null>(null);
  const users = useQuery({ queryKey: usersKey, queryFn: () => api<Page<User>>('GET', '/api/v1/users?page=0&size=100') });
  const toggle = useApiMutation((user: User) => api<User>('POST', `/api/v1/users/${user.id}/${user.enabled ? 'disable' : 'enable'}`), {
    invalidate: [usersKey],
    success: (user) => `${user.username} ${user.enabled ? 'diaktifkan' : 'dinonaktifkan; semua sesinya diakhiri'}`,
  });

  return (
    <Stack>
      <Group justify="space-between">
        <PageTitle>Pengguna</PageTitle>
        <Button onClick={() => setCreating(true)}>Tambah operator</Button>
      </Group>
      {users.isPending && <LoadingState label="Memuat pengguna…" />}
      {users.error && <QueryError error={users.error} onRetry={() => void users.refetch()} />}
      {toggle.error && <Alert color="red">{errorMessage(toggle.error)}</Alert>}

      {users.data?.content.map((user) => (
        <Card key={user.id} withBorder>
          <Group justify="space-between" wrap="nowrap">
            <Stack gap={2}>
              <Group gap="xs">
                <Text fw={600}>{user.username}</Text>
                {!user.enabled && <Badge color="gray">Nonaktif</Badge>}
              </Group>
              <Text size="sm" c="dimmed">
                {user.role && ROLE_LABELS[user.role]}
              </Text>
            </Stack>
            {/* The server never lets the owner account be disabled or reset from here, so no buttons are offered. */}
            {user.role !== 'OWNER' && (
              <Group gap="xs">
                <Button size="xs" variant="light" onClick={() => setResetting(user)}>
                  Reset password
                </Button>
                <Button size="xs" variant="light" color={user.enabled ? 'red' : undefined} onClick={() => toggle.mutate(user)} loading={toggle.isPending && toggle.variables?.id === user.id}>
                  {user.enabled ? 'Nonaktifkan' : 'Aktifkan'}
                </Button>
              </Group>
            )}
          </Group>
        </Card>
      ))}

      <Modal opened={creating} onClose={() => setCreating(false)} title="Tambah operator" fullScreen={narrow}>
        <CreateUserForm onDone={() => setCreating(false)} />
      </Modal>
      <Modal opened={resetting !== null} onClose={() => setResetting(null)} title={`Reset password ${resetting?.username ?? ''}`} fullScreen={narrow}>
        {resetting && <ResetPasswordForm user={resetting} onDone={() => setResetting(null)} />}
      </Modal>
    </Stack>
  );
}

function CreateUserForm({ onDone }: { onDone: () => void }) {
  const [form, setForm] = useState<CreateUserRequest>({ username: '', password: '', role: 'PROCESSING_OPERATOR' });
  const create = useApiMutation((request: CreateUserRequest) => api<User>('POST', '/api/v1/users', request), {
    invalidate: [usersKey],
    success: (user) => `${user.username} ditambahkan`,
    onSuccess: onDone,
  });
  const problem = form.password ? passwordProblem(form.password) : null;

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    create.mutate(form);
  }

  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {create.error && <Alert color="red">{errorMessage(create.error)}</Alert>}
        <TextInput label="Username" maxLength={50} value={form.username} onChange={(e) => setForm({ ...form, username: e.currentTarget.value })} autoComplete="off" required />
        <Select
          label="Peran"
          data={[
            { value: 'PROCESSING_OPERATOR', label: ROLE_LABELS.PROCESSING_OPERATOR },
            { value: 'ROASTING_OPERATOR', label: ROLE_LABELS.ROASTING_OPERATOR },
            { value: 'CASHIER', label: ROLE_LABELS.CASHIER },
          ]}
          value={form.role}
          onChange={(value) => value && setForm({ ...form, role: value as CreateUserRequest['role'] })}
          allowDeselect={false}
          required
        />
        <PasswordInput
          label="Password awal"
          description="Minimal 12 karakter; minta operator menggantinya setelah login"
          error={problem}
          value={form.password}
          onChange={(e) => setForm({ ...form, password: e.currentTarget.value })}
          autoComplete="new-password"
          required
        />
        <Button type="submit" loading={create.isPending} disabled={problem !== null}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}

function ResetPasswordForm({ user, onDone }: { user: User; onDone: () => void }) {
  const [form, setForm] = useState<SetPasswordRequest>({ newPassword: '' });
  const reset = useApiMutation((request: SetPasswordRequest) => api('POST', `/api/v1/users/${user.id}/reset-password`, request), {
    invalidate: [usersKey],
    success: () => `Password ${user.username} direset; semua sesinya diakhiri`,
    onSuccess: onDone,
  });
  const problem = form.newPassword ? passwordProblem(form.newPassword) : null;

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    reset.mutate(form);
  }

  return (
    <form onSubmit={handleSubmit}>
      <Stack>
        {reset.error && <Alert color="red">{errorMessage(reset.error)}</Alert>}
        <PasswordInput label="Password baru" error={problem} value={form.newPassword} onChange={(e) => setForm({ newPassword: e.currentTarget.value })} autoComplete="new-password" required />
        <Button type="submit" loading={reset.isPending} disabled={problem !== null}>
          Simpan
        </Button>
      </Stack>
    </form>
  );
}
