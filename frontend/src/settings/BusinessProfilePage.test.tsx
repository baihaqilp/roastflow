import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { BusinessProfilePage } from './BusinessProfilePage';

afterEach(() => vi.unstubAllGlobals());

it('fills the letterhead and bank account the invoices print', async () => {
  const fetchMock = vi.fn(async (_path: string, init?: RequestInit) =>
    jsonResponse(200, init?.method === 'PUT' ? JSON.parse(String(init.body)) : {}),
  );
  vi.stubGlobal('fetch', fetchMock);
  renderRoute([{ path: '/business-profile', element: <BusinessProfilePage /> }], '/business-profile');

  await userEvent.type(await screen.findByLabelText(/Nama usaha/), 'Rehas Kopi');
  await userEvent.type(screen.getByLabelText(/Nomor rekening/), '0013 1646 0622');
  await userEvent.type(screen.getByLabelText(/Atas nama/), 'Pemilik');
  await userEvent.click(screen.getByRole('button', { name: 'Simpan' }));

  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/v1/business-profile', expect.objectContaining({ method: 'PUT' })));
  const sent = JSON.parse(String(fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT')?.[1]?.body));
  expect(sent).toMatchObject({ businessName: 'Rehas Kopi', bankAccountNumber: '0013 1646 0622', bankAccountHolder: 'Pemilik' });
});
