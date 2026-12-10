import { formatMoney, newIdempotencyKey, parseAmount, parseUtc } from './format';

describe('format', () => {
  it('money in BRL and dates of the bank in UTC', () => {
    expect(formatMoney(1234.5).replace(/\s/g, ' ')).toBe('R$ 1.234,50');
    expect(formatMoney(null)).toBe('');
    expect(parseUtc('2026-12-09T22:00:00')!.toISOString()).toBe('2026-12-09T22:00:00.000Z');
    expect(parseUtc('nope')).toBeNull();
  });

  it('reads the amount the customer types', () => {
    expect(parseAmount('50')).toBe(50);
    expect(parseAmount('50,5')).toBe(50.5);
    expect(parseAmount('R$ 1.000,25')).toBe(1000.25);
    expect(parseAmount('1.000')).toBe(1000);
    expect(parseAmount('1.50')).toBe(1.5);
    for (const invalid of ['', '0', '-1', '1,234', 'abc', '10,']) {
      expect(parseAmount(invalid)).toBeNull();
    }
  });

  it('a new idempotency key each time', () => {
    expect(newIdempotencyKey()).toMatch(/^bank-demo-[0-9a-f-]{36}$/);
    expect(newIdempotencyKey()).not.toBe(newIdempotencyKey());
  });
});
