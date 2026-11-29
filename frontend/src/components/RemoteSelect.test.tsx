import { MantineProvider } from '@mantine/core';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, expect, it, vi } from 'vitest';
import { jsonResponse } from '../test/render';
import { theme } from '../theme';
import { RemoteSelect } from './RemoteSelect';

afterEach(() => vi.unstubAllGlobals());

it('searches the server as the user types and returns the chosen id', async () => {
  const fetchMock = vi.fn(async (input: string) =>
    jsonResponse(200, {
      content: input.includes('q=budi') ? [{ id: 's1', name: 'Pak Budi' }] : [{ id: 's9', name: 'Bu Sari' }],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    }),
  );
  vi.stubGlobal('fetch', fetchMock);
  const onChange = vi.fn();
  render(
    <MantineProvider env="test" theme={theme}>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <RemoteSelect label="Supplier" path="/api/v1/suppliers" queryKey={['suppliers']} value={undefined} onChange={onChange} />
      </QueryClientProvider>
    </MantineProvider>,
  );

  await userEvent.type(screen.getByRole('combobox', { name: 'Supplier' }), 'budi');
  // "Pak Budi" does not start with the typed text; it shows because the server matched it, not Mantine's filter.
  await userEvent.click(await screen.findByRole('option', { name: 'Pak Budi' }));

  expect(fetchMock.mock.calls.map(([input]) => input)).toContainEqual(expect.stringContaining('/api/v1/suppliers?q=budi'));
  expect(onChange).toHaveBeenLastCalledWith('s1');
});
