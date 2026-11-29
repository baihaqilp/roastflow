import { getSession, setSession } from '../auth/session';
import type { ApiErrorBody, TokenResponse } from './types';

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

let refreshing: Promise<boolean> | null = null;

// One refresh at a time: parallel 401s share it, because a second use of the same refresh cookie
// would look like a replay to the server and end every session.
export function refreshSession(): Promise<boolean> {
  refreshing ??= fetch('/api/v1/auth/refresh', { method: 'POST', credentials: 'same-origin' })
    .then(async (response) => {
      if (!response.ok) {
        setSession(null);
        return false;
      }
      setSession(((await response.json()) as TokenResponse).accessToken ?? null);
      return true;
    })
    .catch(() => {
      setSession(null);
      return false;
    })
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

export async function api<T>(method: string, path: string, body?: unknown, retryOnUnauthorized = true): Promise<T> {
  const headers: Record<string, string> = {};
  const token = getSession()?.accessToken;
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const response = await fetch(path, {
    method,
    headers,
    credentials: 'same-origin',
    body: body === undefined ? undefined : JSON.stringify(body),
  });

  if (response.status === 401 && retryOnUnauthorized && !path.startsWith('/api/v1/auth/')) {
    if (await refreshSession()) return api<T>(method, path, body, false);
  }
  if (!response.ok) {
    const error = (await response.json().catch(() => null)) as ApiErrorBody | null;
    throw new ApiError(response.status, error?.message ?? `Request failed (${response.status})`);
  }
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export async function login(username: string, password: string): Promise<void> {
  const tokens = await api<TokenResponse>('POST', '/api/v1/auth/login', { username, password });
  setSession(tokens.accessToken ?? null);
}

export async function logout(): Promise<void> {
  try {
    await api<void>('POST', '/api/v1/auth/logout');
  } finally {
    setSession(null);
  }
}

export function errorMessage(error: unknown): string {
  return error instanceof ApiError ? error.message : 'Tidak dapat terhubung ke server';
}
