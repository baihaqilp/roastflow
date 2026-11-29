// The access token lives only in memory (ADR-029); the refresh token is an HttpOnly cookie this code cannot read.
export type Role = 'OWNER' | 'PROCESSING_OPERATOR' | 'ROASTING_OPERATOR' | 'CASHIER';

export interface Session {
  accessToken: string;
  userId: string;
  username: string;
  roles: Role[];
}

type Listener = () => void;

let current: Session | null = null;
const listeners = new Set<Listener>();

export function getSession(): Session | null {
  return current;
}

export function setSession(accessToken: string | null): void {
  current = accessToken ? decode(accessToken) : null;
  listeners.forEach((listener) => listener());
}

export function subscribe(listener: Listener): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

// Claims are read only to choose what to show; the server checks the signature and the roles on every call.
function decode(accessToken: string): Session {
  const payload = accessToken.split('.')[1] ?? '';
  const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'));
  const claims = JSON.parse(json) as { sub: string; username: string; roles: Role[] };
  return { accessToken, userId: claims.sub, username: claims.username, roles: claims.roles };
}
