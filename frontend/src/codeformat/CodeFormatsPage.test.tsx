import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse, renderRoute } from '../test/render';
import { CodeFormatsPage } from './CodeFormatsPage';

const formats = [
  { codeType: 'CHERRY_LOT', pattern: 'CH-{YYYY}-{SEQ:4}', nextExample: 'CH-2026-0003' },
  { codeType: 'SORTED_GOOD', pattern: '{PARENT}-G{SEQ:1}', nextExample: 'GB-2026-0001-G1' },
];

afterEach(() => vi.unstubAllGlobals());

function stubServer(handle: (method: string, path: string, body: { pattern?: string }) => Response | undefined) {
  const fetchMock = vi.fn(async (path: string, init?: RequestInit) => {
    const body = init?.body ? (JSON.parse(String(init.body)) as { pattern?: string }) : {};
    return handle(init?.method ?? 'GET', path, body) ?? jsonResponse(200, formats);
  });
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

function render() {
  renderRoute([{ path: '/code-formats', element: <CodeFormatsPage /> }], '/code-formats');
}

it('shows each format with the code it will produce next', async () => {
  stubServer(() => undefined);
  render();

  expect(await screen.findByLabelText('Cherry lot')).toHaveValue('CH-{YYYY}-{SEQ:4}');
  expect(screen.getByText('Kode berikutnya: CH-2026-0003')).toBeInTheDocument();
  expect(screen.getByText('Kode berikutnya: GB-2026-0001-G1')).toBeInTheDocument();
  expect(screen.getAllByRole('button', { name: 'Simpan' })[0]).toBeDisabled();
});

it('previews an edited format and saves it', async () => {
  const fetchMock = stubServer((method, path, body) => {
    if (path.endsWith('/preview')) return jsonResponse(200, { pattern: body.pattern, nextExample: 'C2603-003' });
    if (method === 'PUT') return jsonResponse(200, { codeType: 'CHERRY_LOT', pattern: body.pattern, nextExample: 'C2603-003' });
    return undefined;
  });
  render();

  const input = await screen.findByLabelText('Cherry lot');
  await userEvent.clear(input);
  await userEvent.type(input, 'C{{YY}{{MM}-{{SEQ:3}');
  expect(await screen.findByText('Kode berikutnya: C2603-003')).toBeInTheDocument();

  await userEvent.click(screen.getAllByRole('button', { name: 'Simpan' })[0]!);
  await waitFor(() =>
    expect(fetchMock).toHaveBeenCalledWith('/api/v1/code-formats/CHERRY_LOT', expect.objectContaining({ method: 'PUT', body: JSON.stringify({ pattern: 'C{YY}{MM}-{SEQ:3}' }) })),
  );
});

it('explains why a format is refused and keeps it from being saved', async () => {
  stubServer((_, path) => (path.endsWith('/preview') ? jsonResponse(422, { status: 422, message: 'Code format must contain {YYYY} or {YY}' }) : undefined));
  render();

  const input = await screen.findByLabelText('Cherry lot');
  await userEvent.clear(input);
  await userEvent.type(input, 'CH-{{SEQ}');

  expect(await screen.findByText('Code format must contain {YYYY} or {YY}')).toBeInTheDocument();
  expect(screen.getAllByRole('button', { name: 'Simpan' })[0]).toBeDisabled();
});
