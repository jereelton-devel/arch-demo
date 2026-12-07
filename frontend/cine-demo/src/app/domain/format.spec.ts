import { formatCountdown, formatMoney, localInputToUtc, parseUtc, secondsLeft } from './format';

describe('format', () => {
  it('reads the LocalDateTime of the simulator as UTC', () => {
    expect(parseUtc('2026-12-08T20:00:00')?.toISOString()).toBe('2026-12-08T20:00:00.000Z');
    expect(parseUtc('2026-12-08T20:00:00Z')?.toISOString()).toBe('2026-12-08T20:00:00.000Z');
    expect(parseUtc(undefined)).toBeNull();
    expect(parseUtc('not a date')).toBeNull();
  });

  it('counts the seconds left to pay', () => {
    const now = new Date('2026-12-08T20:00:00Z');
    expect(secondsLeft('2026-12-08T20:01:30', now)).toBe(90);
    expect(secondsLeft('2026-12-08T19:59:00', now)).toBe(0);
    expect(formatCountdown(90)).toBe('01:30');
    expect(formatCountdown(0)).toBe('00:00');
  });

  it('formats money in BRL', () => {
    expect(formatMoney(25).replace(/\s/g, ' ')).toBe('R$ 25,00');
    expect(formatMoney(null)).toBe('');
  });

  it('sends the local datetime input as UTC without zone', () => {
    const local = '2026-12-08T20:00';
    expect(localInputToUtc(local)).toBe(new Date(local).toISOString().slice(0, 19));
    expect(localInputToUtc('')).toBeUndefined();
  });
});
