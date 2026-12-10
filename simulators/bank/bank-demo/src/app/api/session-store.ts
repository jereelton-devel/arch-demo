import { Injectable, computed, signal } from '@angular/core';
import { Session } from '../models';
import { parseUtc } from '../domain/format';

const KEY = 'bank-demo.session';

/**
 * Session of the bank app: the token lives only in the sessionStorage of this tab (closing the tab ends it), as a
 * bank app does. The bank also ends it after 30 minutes.
 */
@Injectable({ providedIn: 'root' })
export class SessionStore {
  private readonly current = signal<Session | null>(SessionStore.read());

  readonly session = this.current.asReadonly();
  readonly loggedIn = computed(() => this.isActive(this.current()));

  start(session: Session): void {
    sessionStorage.setItem(KEY, JSON.stringify(session));
    this.current.set(session);
  }

  end(): void {
    sessionStorage.removeItem(KEY);
    this.current.set(null);
  }

  token(): string | null {
    const session = this.current();
    return this.isActive(session) ? session!.token : null;
  }

  private isActive(session: Session | null, now: Date = new Date()): boolean {
    const expiresAt = parseUtc(session?.expiresAt);
    return !!session && !!expiresAt && expiresAt.getTime() > now.getTime();
  }

  private static read(): Session | null {
    try {
      const raw = sessionStorage.getItem(KEY);
      return raw ? (JSON.parse(raw) as Session) : null;
    } catch {
      return null;
    }
  }
}
