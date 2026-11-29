import { useSyncExternalStore } from 'react';
import { getSession, subscribe, type Role, type Session } from './session';

export function useSession(): Session | null {
  return useSyncExternalStore(subscribe, getSession);
}

export function hasAnyRole(session: Session | null, ...roles: Role[]): boolean {
  return session?.roles.some((role) => roles.includes(role)) ?? false;
}
