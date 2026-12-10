import ptBR from './pt-BR.json';
import { I18n } from './i18n';

describe('i18n', () => {
  const i18n = new I18n();

  it('every error code, kind, status and return reason of the bank has a text', () => {
    for (const code of [14000, 14001, 14002, 14003, 14004, 14010, 14011, 14012, 14013, 14014, 14015, 14016]) {
      expect(i18n.has(`error.${code}`)).toBe(true);
    }
    for (const key of ['kind.PIX_OUT', 'kind.PIX_RETURN', 'kind.DEPOSIT', 'status.PENDING_NOTICE', 'status.SETTLED',
      'status.RETURNED', 'reason.CHARGE_EXPIRED', 'reason.CHARGE_NOT_PENDING', 'reason.AMOUNT_MISMATCH',
      'reason.UNKNOWN_CODE', 'reason.RECEIVER_UNAVAILABLE', 'reason.REJECTED']) {
      expect(i18n.has(key)).toBe(true);
    }
  });

  it('fills the parameters and says it is not real money', () => {
    expect(i18n.t('home.hello', { name: 'Maria' })).toBe('Olá, Maria');
    expect(ptBR['app.demoBand']).toContain('sem dinheiro real');
    expect(i18n.t('missing.key')).toBe('missing.key');
  });
});
