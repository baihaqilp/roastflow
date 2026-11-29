import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { LoginPage } from './LoginPage';

afterEach(() => vi.unstubAllGlobals());

it('shows the server message when login fails', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => jsonResponse(401, { message: 'Invalid username or password' })));
  renderRoute([{ path: '/login', element: <LoginPage /> }], '/login');

  await userEvent.type(screen.getByLabelText(/Username/), 'budi');
  await userEvent.type(screen.getByLabelText(/Password/), 'wrong-password-1');
  await userEvent.click(screen.getByRole('button', { name: 'Masuk' }));

  expect(await screen.findByText('Invalid username or password')).toBeInTheDocument();
});
