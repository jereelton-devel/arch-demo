/** Formats of the simulator values: money in BRL, and dates in UTC without zone (LocalDateTime). */

const money = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const dateTime = new Intl.DateTimeFormat('pt-BR', {
  day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit',
});
const time = new Intl.DateTimeFormat('pt-BR', { hour: '2-digit', minute: '2-digit', second: '2-digit' });

export function formatMoney(value: number | null | undefined): string {
  return value == null ? '' : money.format(value);
}

/** The simulator sends LocalDateTime in UTC without the zone ("2026-12-08T20:00:00"); events already end in Z. */
export function parseUtc(value: string | null | undefined): Date | null {
  if (!value) {
    return null;
  }
  const iso = /[zZ]|[+-]\d{2}:?\d{2}$/.test(value) ? value : `${value}Z`;
  const date = new Date(iso);
  return isNaN(date.getTime()) ? null : date;
}

export function formatDateTime(value: string | null | undefined): string {
  const date = parseUtc(value);
  return date ? dateTime.format(date) : '';
}

export function formatTime(value: string | null | undefined): string {
  const date = parseUtc(value);
  return date ? time.format(date) : '';
}

/** Seconds left until the deadline (0 when over). */
export function secondsLeft(deadline: string | null | undefined, now: Date = new Date()): number {
  const date = parseUtc(deadline);
  return date ? Math.max(0, Math.floor((date.getTime() - now.getTime()) / 1000)) : 0;
}

/** "mm:ss" of a number of seconds. */
export function formatCountdown(seconds: number): string {
  const s = Math.max(0, Math.floor(seconds));
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`;
}

/** Value of an <input type="datetime-local"> (local time) as the LocalDateTime in UTC the simulator expects. */
export function localInputToUtc(value: string): string | undefined {
  if (!value) {
    return undefined;
  }
  const date = new Date(value);
  return isNaN(date.getTime()) ? undefined : date.toISOString().slice(0, 19);
}
