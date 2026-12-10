/** Card typed in the checkout (spec 034): checked in the form, decided by the test cards in the simulator. */

export type CardField = 'holder' | 'number' | 'expiry' | 'cvv';

export const TEST_CARDS = [
  { number: '4111 1111 1111 1111', outcome: 'approved' },
  { number: '4000 0000 0000 0002', outcome: 'refused' },
  { number: '4000 0000 0000 0010', outcome: 'approvedWithoutInvoice' },
] as const;

export function digitsOf(value: string): string {
  return (value || '').replace(/\D/g, '');
}

export function luhn(digits: string): boolean {
  if (!/^\d+$/.test(digits)) {
    return false;
  }
  let sum = 0;
  let twice = false;
  for (let i = digits.length - 1; i >= 0; i--) {
    let digit = Number(digits[i]);
    if (twice) {
      digit *= 2;
      if (digit > 9) {
        digit -= 9;
      }
    }
    sum += digit;
    twice = !twice;
  }
  return sum % 10 === 0;
}

/** Groups of 4 digits while typing ("4111111111111111" -> "4111 1111 1111 1111"), at most 19 digits. */
export function formatCardNumber(value: string): string {
  return digitsOf(value).slice(0, 19).replace(/(\d{4})(?=\d)/g, '$1 ');
}

/** MM/YY while typing ("1230" -> "12/30"). */
export function formatExpiry(value: string): string {
  const digits = digitsOf(value).slice(0, 4);
  return digits.length > 2 ? `${digits.slice(0, 2)}/${digits.slice(2)}` : digits;
}

/** Invalid fields of the card (same rules as the simulator, which checks again), empty when valid. */
export function invalidCardFields(card: { holder: string; number: string; expiry: string; cvv: string },
                                  today: Date = new Date()): CardField[] {
  const invalid: CardField[] = [];
  if ((card.holder || '').trim().length < 2) {
    invalid.push('holder');
  }
  const digits = digitsOf(card.number);
  if (digits.length < 13 || digits.length > 19 || !luhn(digits)) {
    invalid.push('number');
  }
  const expiry = /^(0[1-9]|1[0-2])\/(\d{2})$/.exec((card.expiry || '').trim());
  if (!expiry) {
    invalid.push('expiry');
  } else {
    const year = 2000 + Number(expiry[2]);
    const month = Number(expiry[1]);
    const current = today.getUTCFullYear() * 12 + today.getUTCMonth() + 1;
    if (year * 12 + month < current) {
      invalid.push('expiry');
    }
  }
  if (!/^\d{3,4}$/.test((card.cvv || '').trim())) {
    invalid.push('cvv');
  }
  return invalid;
}
