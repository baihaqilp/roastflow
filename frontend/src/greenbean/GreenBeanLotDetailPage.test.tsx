import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { GreenBeanLotDetailPage } from './GreenBeanLotDetailPage';

const lot = { id: 'l1', lotCode: 'GB-001', grade: 'UNSORTED', status: 'AVAILABLE', processingMethod: 'NATURAL', initialWeightKg: 5, remainingWeightKg: 5, restingEndDate: '2026-01-01' };

beforeEach(() =>
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: string) => (input.endsWith('/l1') ? jsonResponse(200, lot) : jsonResponse(200, []))),
  ),
);
afterEach(() => vi.unstubAllGlobals());

async function openSortForm() {
  renderRoute([{ path: '/green-bean-lots/:id', element: <GreenBeanLotDetailPage /> }], '/green-bean-lots/l1');
  await userEvent.click(await screen.findByRole('button', { name: 'Sortir' }));
}

it('offers an optional lot code only for outputs that have weight and previews the unaccounted rest', async () => {
  await openSortForm();
  expect(screen.queryByLabelText(/Kode lot GOOD/)).not.toBeInTheDocument();

  await userEvent.type(screen.getByLabelText(/disortir/), '5');
  await userEvent.type(screen.getByLabelText(/^GOOD/), '4.2');
  await userEvent.type(screen.getByLabelText(/^DEFECT/), '0.6');

  // Left empty, the server generates the code from this lot's code (ADR-030).
  expect(screen.getByLabelText(/Kode lot GOOD/)).not.toBeRequired();
  expect(screen.getByLabelText(/Kode lot DEFECT/)).not.toBeRequired();
  expect(screen.getByText(/Tak terhitung .*: 0.2 kg/)).toBeInTheDocument();
});

it('blocks saving when GOOD and DEFECT exceed the sorted input', async () => {
  await openSortForm();

  await userEvent.type(screen.getByLabelText(/disortir/), '5');
  await userEvent.type(screen.getByLabelText(/^GOOD/), '4.5');
  await userEvent.type(screen.getByLabelText(/^DEFECT/), '1');

  expect(screen.getByText('GOOD + DEFECT melebihi input sebesar 0.5 kg')).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Simpan' })).toBeDisabled();
});

it('does not offer disposition for an unsorted lot', async () => {
  renderRoute([{ path: '/green-bean-lots/:id', element: <GreenBeanLotDetailPage /> }], '/green-bean-lots/l1');
  await screen.findByRole('button', { name: 'Sortir' });

  expect(screen.queryByRole('button', { name: 'Bagikan / jual' })).not.toBeInTheDocument();
});
