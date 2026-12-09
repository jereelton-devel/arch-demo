import { Account, Entry, PixPayment, PixPreview } from '../models';

export const PIX_CODE = 'PIX-PARTNER-SIM|c0ffee00-0000-4000-8000-000000000002|50.00';

export function account(overrides: Partial<Account> = {}): Account {
  return { holderName: 'Maria Silva', branch: '0001', account: '12345-6', balance: 1000, ...overrides };
}

export function entry(overrides: Partial<Entry> = {}): Entry {
  return {
    id: 'e-1', kind: 'PIX_OUT', amount: 50, counterparty: 'Cine Demo', description: 'O Ultimo Algoritmo',
    status: 'SETTLED', endToEndId: 'E99999999202612092200abcdefghijk', createdAt: '2026-12-09T22:00:00', ...overrides,
  };
}

export function preview(overrides: Partial<PixPreview> = {}): PixPreview {
  return { receiverName: 'Cine Demo', amount: 50, expiresAt: '2026-12-09T22:10:00', description: 'O Ultimo Algoritmo', ...overrides };
}

export function payment(overrides: Partial<PixPayment> = {}): PixPayment {
  return {
    endToEndId: 'E99999999202612092200abcdefghijk', status: 'SETTLED', receiverName: 'Cine Demo', amount: 50,
    description: 'O Ultimo Algoritmo', createdAt: '2026-12-09T22:00:00', ...overrides,
  };
}
