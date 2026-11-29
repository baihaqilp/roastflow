import { screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { GreenBeanLotDetailPage } from './GreenBeanLotDetailPage';

afterEach(() => vi.unstubAllGlobals());

function stub(grade: string, dispositions: unknown[]) {
  const lot = { id: 'l1', lotCode: 'GB-D-1', grade, status: 'AVAILABLE', initialWeightKg: 1, remainingWeightKg: 0.4, restingEndDate: '2026-01-01' };
  const fetchMock = vi.fn(async (input: string) => {
    if (input.endsWith('/l1')) return jsonResponse(200, lot);
    if (input.endsWith('/dispositions')) return jsonResponse(200, dispositions);
    return jsonResponse(200, []);
  });
  vi.stubGlobal('fetch', fetchMock);
  renderRoute([{ path: '/green-bean-lots/:id', element: <GreenBeanLotDetailPage /> }], '/green-bean-lots/l1');
  return fetchMock;
}

it('lists where a DEFECT lot went, with the notes', async () => {
  stub('DEFECT', [{ id: 'd1', dispositionType: 'SOLD', dispositionDate: '2026-10-13', weightKg: 0.6, notes: 'Pak Joko, Rp 20.000/kg' }]);

  expect(await screen.findByRole('cell', { name: 'Dijual' })).toBeInTheDocument();
  expect(screen.getByRole('cell', { name: '0.6 kg' })).toBeInTheDocument();
  expect(screen.getByRole('cell', { name: 'Pak Joko, Rp 20.000/kg' })).toBeInTheDocument();
});

it('says so when nothing has left a DEFECT lot yet', async () => {
  stub('DEFECT', []);

  expect(await screen.findByText('Belum ada yang dibagikan atau dijual dari lot ini.')).toBeInTheDocument();
});

it('does not ask for dispositions of lots that cannot have any', async () => {
  const fetchMock = stub('GOOD', []);

  await screen.findByRole('heading', { level: 1, name: 'GB-D-1' });

  expect(fetchMock.mock.calls.map(([input]) => input)).not.toContainEqual(expect.stringContaining('/dispositions'));
  expect(screen.queryByText('Riwayat disposisi')).not.toBeInTheDocument();
});
