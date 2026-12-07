import { formatCardNumber, formatExpiry, invalidCardFields, luhn } from './card';

describe('card', () => {
  const today = new Date(Date.UTC(2026, 11, 7));
  const valid = { holder: 'MARIA SILVA', number: '4111 1111 1111 1111', expiry: '12/30', cvv: '123' };

  it('checks the Luhn digit of the test cards', () => {
    expect(luhn('4111111111111111')).toBe(true);
    expect(luhn('4000000000000002')).toBe(true);
    expect(luhn('4000000000000010')).toBe(true);
    expect(luhn('4111111111111112')).toBe(false);
    expect(luhn('')).toBe(false);
  });

  it('formats the number and the expiry while typing', () => {
    expect(formatCardNumber('4111111111111111')).toBe('4111 1111 1111 1111');
    expect(formatCardNumber('4111-11a')).toBe('4111 11');
    expect(formatExpiry('1230')).toBe('12/30');
    expect(formatExpiry('1')).toBe('1');
  });

  it('names the invalid fields', () => {
    expect(invalidCardFields(valid, today)).toEqual([]);
    expect(invalidCardFields({ ...valid, number: '4111 1111 1111 1112' }, today)).toEqual(['number']);
    expect(invalidCardFields({ ...valid, expiry: '11/26' }, today)).toEqual(['expiry']);
    expect(invalidCardFields({ ...valid, expiry: '12/26' }, today)).toEqual([]);
    expect(invalidCardFields({ ...valid, expiry: '13/30' }, today)).toEqual(['expiry']);
    expect(invalidCardFields({ holder: ' ', number: '', expiry: '', cvv: '1' }, today))
      .toEqual(['holder', 'number', 'expiry', 'cvv']);
  });
});
