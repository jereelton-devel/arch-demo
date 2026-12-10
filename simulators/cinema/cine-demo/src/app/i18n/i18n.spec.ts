import { I18n } from './i18n';
import ptBR from './pt-BR.json';

describe('I18n', () => {
  const i18n = new I18n();

  it('replaces the parameters', () => {
    expect(i18n.t('checkout.timeLeft', { time: '09:59' })).toBe('Tempo para pagar: 09:59');
  });

  it('shows the key of a missing text', () => {
    expect(i18n.t('missing.key')).toBe('missing.key');
  });

  it('has a text for every simulator error the screens can show', () => {
    for (const code of [9000, 9001, 9003, 9004, 9005, 9006, 9007, 9009, 9010, 9011, 9013, 9015, 9016, 9017, 9018,
      9019, 9020, 9021]) {
      expect(i18n.has(`error.${code}`)).toBe(true);
    }
  });

  it('has a text for every status, method and seat state', () => {
    for (const key of ['PENDING', 'PAID', 'REFUSED', 'EXPIRED', 'REFUNDED', 'RESERVED', 'CONFIRMED', 'RELEASED',
      'SCHEDULED', 'CANCELED']) {
      expect(i18n.has(`status.${key}`)).toBe(true);
    }
    expect(Object.keys(ptBR).filter(key => key.startsWith('method.'))).toEqual(['method.PIX', 'method.CREDIT_CARD', 'method.DEBIT_CARD']);
  });
});
