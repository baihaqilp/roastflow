import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { RoastableLotsPage } from './RoastableLotsPage';

const fetchMock = vi.fn(async (_input: string) =>
  jsonResponse(200, {
    content: [
      { id: 'g1', lotCode: 'GB-G-READY', grade: 'GOOD', processingMethod: 'NATURAL', remainingWeightKg: 4.2, restingEndDate: '2026-01-01' },
      { id: 'g2', lotCode: 'GB-G-RESTING', grade: 'GOOD', processingMethod: 'WASHED', remainingWeightKg: 3, restingEndDate: '2999-01-01' },
    ],
    page: 0,
    size: 100,
    totalElements: 2,
    totalPages: 1,
  }),
);

beforeEach(() => vi.stubGlobal('fetch', fetchMock));
afterEach(() => {
  fetchMock.mockClear();
  vi.unstubAllGlobals();
});

it('asks the server for available GOOD lots and only lets rested ones be roasted', async () => {
  renderRoute([{ path: '/roastable-lots', element: <RoastableLotsPage /> }], '/roastable-lots');

  const ready = (await screen.findByText('GB-G-READY')).closest('.mantine-Card-root') as HTMLElement;
  const resting = screen.getByText('GB-G-RESTING').closest('.mantine-Card-root') as HTMLElement;

  expect(fetchMock.mock.calls[0]?.[0]).toContain('grade=GOOD&status=AVAILABLE');
  expect(within(ready).getByRole('button', { name: 'Roasting' })).toBeEnabled();
  expect(within(resting).getByRole('button', { name: 'Roasting' })).toBeDisabled();
  expect(within(resting).getByText('Resting sampai 2999-01-01')).toBeInTheDocument();
});

it('shows the roast loss as an estimate while typing the measured weights', async () => {
  renderRoute([{ path: '/roastable-lots', element: <RoastableLotsPage /> }], '/roastable-lots');
  const ready = (await screen.findByText('GB-G-READY')).closest('.mantine-Card-root') as HTMLElement;

  await userEvent.click(within(ready).getByRole('button', { name: 'Roasting' }));
  await userEvent.type(await screen.findByLabelText(/Green bean masuk/), '1.25');
  await userEvent.type(screen.getByLabelText(/Hasil roasting/), '1.01');

  expect(await screen.findByText(/Perkiraan susut 19.2%/)).toBeInTheDocument();
});
