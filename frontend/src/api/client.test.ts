import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { getSession, setSession } from '../auth/session';
import { ApiError, api, login, logout } from './client';

function token(username: string): string {
  const payload = btoa(JSON.stringify({ sub: 'user-1', username, roles: ['OWNER'] }));
  return `header.${payload.replace(/=+$/, '')}.signature`;
}

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const fetchMock = vi.fn<typeof fetch>();

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
  setSession(token('old'));
});

afterEach(() => {
  fetchMock.mockReset();
  vi.unstubAllGlobals();
});

it('refreshes once on 401 and retries with the new token', async () => {
  fetchMock
    .mockResolvedValueOnce(json(401, { message: 'Authentication required' }))
    .mockResolvedValueOnce(json(200, { accessToken: token('new') }))
    .mockResolvedValueOnce(json(200, { content: [] }));

  await expect(api('GET', '/api/v1/processing-batches')).resolves.toEqual({ content: [] });

  expect(fetchMock.mock.calls[1]?.[0]).toBe('/api/v1/auth/refresh');
  const retry = fetchMock.mock.calls[2]?.[1]?.headers as Record<string, string>;
  expect(retry.Authorization).toBe(`Bearer ${token('new')}`);
  expect(getSession()?.username).toBe('new');
});

// A second use of the same refresh cookie would look like a replay and end every session on the server.
it('shares one refresh between parallel 401 responses', async () => {
  fetchMock.mockImplementation(async (input) => {
    if (input === '/api/v1/auth/refresh') return json(200, { accessToken: token('new') });
    const headers = fetchMock.mock.calls.at(-1)?.[1]?.headers as Record<string, string>;
    return headers.Authorization === `Bearer ${token('new')}` ? json(200, {}) : json(401, {});
  });

  await Promise.all([api('GET', '/api/v1/a'), api('GET', '/api/v1/b'), api('GET', '/api/v1/c')]);

  expect(fetchMock.mock.calls.filter(([input]) => input === '/api/v1/auth/refresh')).toHaveLength(1);
});

it('ends the session when the refresh is rejected', async () => {
  fetchMock.mockResolvedValueOnce(json(401, {})).mockResolvedValueOnce(json(401, {}));

  await expect(api('GET', '/api/v1/processing-batches')).rejects.toMatchObject({ status: 401 });
  expect(getSession()).toBeNull();
});

it('surfaces the server message of business rule errors', async () => {
  fetchMock.mockResolvedValueOnce(json(422, { message: 'Steps before drying are incomplete' }));

  const error = await api('POST', '/api/v1/processing-batches/1/start-drying', {}).catch((e: unknown) => e);

  expect(error).toBeInstanceOf(ApiError);
  expect(error).toMatchObject({ status: 422, message: 'Steps before drying are incomplete' });
});

it('logs in with same-origin credentials and keeps only the access token', async () => {
  setSession(null);
  fetchMock.mockResolvedValueOnce(json(200, { accessToken: token('budi'), refreshToken: null }));

  await login('budi', 'correct-horse-battery');

  expect(fetchMock.mock.calls[0]?.[1]?.credentials).toBe('same-origin');
  expect(getSession()?.username).toBe('budi');
});

it('clears the session on logout even when the server call fails', async () => {
  fetchMock.mockResolvedValueOnce(json(401, {}));

  await expect(logout()).rejects.toBeInstanceOf(ApiError);
  expect(getSession()).toBeNull();
});
