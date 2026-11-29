import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { UsersPage } from './UsersPage';

beforeEach(() =>
  vi.stubGlobal(
    'fetch',
    vi.fn(async () =>
      jsonResponse(200, {
        content: [
          { id: 'u1', username: 'owner', role: 'OWNER', enabled: true },
          { id: 'u2', username: 'budi', role: 'PROCESSING_OPERATOR', enabled: true },
        ],
        page: 0,
        size: 100,
        totalElements: 2,
        totalPages: 1,
      }),
    ),
  ),
);
afterEach(() => vi.unstubAllGlobals());

it('offers account actions only for operators, never for the owner', async () => {
  renderRoute([{ path: '/users', element: <UsersPage /> }], '/users');

  const owner = (await screen.findByText('owner')).closest('.mantine-Card-root') as HTMLElement;
  const operator = screen.getByText('budi').closest('.mantine-Card-root') as HTMLElement;

  expect(within(owner).queryByRole('button')).not.toBeInTheDocument();
  expect(within(operator).getByRole('button', { name: 'Nonaktifkan' })).toBeInTheDocument();
  expect(within(operator).getByRole('button', { name: 'Reset password' })).toBeInTheDocument();
});

it('holds a new operator back until the password meets the policy', async () => {
  renderRoute([{ path: '/users', element: <UsersPage /> }], '/users');
  await userEvent.click(await screen.findByRole('button', { name: 'Tambah operator' }));

  await userEvent.type(screen.getByLabelText(/Username/), 'sari');
  await userEvent.type(screen.getByLabelText(/Password awal/), 'short-pass');

  expect(screen.getByText('Minimal 12 karakter')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Simpan' })).toBeDisabled();

  await userEvent.type(screen.getByLabelText(/Password awal/), '-ok!');
  expect(screen.getByRole('button', { name: 'Simpan' })).toBeEnabled();
});
