import { Alert, Button, Paper, PasswordInput, Stack } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { ApiError, api } from '../api/client';
import type { components } from '../api/schema';
import { setSession } from '../auth/session';
import { PageTitle } from '../components/PageTitle';

type ChangePasswordRequest = components['schemas']['ChangePasswordRequest'];

export function ChangePasswordPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState<ChangePasswordRequest>({ currentPassword: '', newPassword: '' });
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await api<void>('POST', '/api/v1/auth/change-password', form);
      // The server ends every session of this user on a password change, so the next step is a fresh login.
      setSession(null);
      notifications.show({ color: 'green', message: 'Password diganti. Silakan masuk lagi.' });
      navigate('/login', { replace: true });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Tidak dapat terhubung ke server');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Paper withBorder p="lg" maw={420}>
      <form onSubmit={handleSubmit}>
        <Stack>
          <PageTitle>Ganti password</PageTitle>
          {error && <Alert color="red">{error}</Alert>}
          <PasswordInput
            label="Password sekarang"
            value={form.currentPassword}
            onChange={(e) => setForm({ ...form, currentPassword: e.currentTarget.value })}
            autoComplete="current-password"
            required
          />
          <PasswordInput
            label="Password baru"
            description="Minimal 12 karakter"
            value={form.newPassword}
            onChange={(e) => setForm({ ...form, newPassword: e.currentTarget.value })}
            autoComplete="new-password"
            minLength={12}
            required
          />
          <Button type="submit" loading={submitting}>
            Simpan
          </Button>
        </Stack>
      </form>
    </Paper>
  );
}
