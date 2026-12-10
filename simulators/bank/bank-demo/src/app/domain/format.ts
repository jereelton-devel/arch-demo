/** Formats of the bank values: money in BRL, and dates in UTC without zone (LocalDateTime). */

const money = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const dateTime = new Intl.DateTimeFormat('pt-BR', {
  day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit',
});

export function formatMoney(value: number | null | undefined): string {
  return value == null ? '' : money.format(value);
}

/** The bank sends LocalDateTime in UTC without the zone ("2026-12-08T20:00:00"). */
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

/** Amount typed by the customer ("50", "50,5", "1.000,00") as a number with 2 decimals, or null when invalid. */
export function parseAmount(value: string | null | undefined): number | null {
  const text = (value ?? '').trim().replace(/\s|R\$/g, '');
  if (!/^\d{1,3}(\.\d{3})*(,\d{1,2})?$|^\d+([,.]\d{1,2})?$/.test(text)) {
    return null;
  }
  /*"1.000,50" and "1.000" use the dot for thousands; "1.50" uses it for the decimals*/
  const normalized = text.includes(',') ? text.replace(/\./g, '').replace(',', '.')
    : /^\d{1,3}(\.\d{3})+$/.test(text) ? text.replace(/\./g, '') : text;
  const amount = Number(normalized);
  return amount > 0 ? Math.round(amount * 100) / 100 : null;
}

/** Key that makes a confirmation pay only once, even when the app sends it again. */
export function newIdempotencyKey(): string {
  return `bank-demo-${crypto.randomUUID()}`;
}
