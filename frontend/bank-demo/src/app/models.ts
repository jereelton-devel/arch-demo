/** Contract of the BANK-SIMULATOR (spec 042). Dates are LocalDateTime in UTC without the zone. */

export interface Session {
  token: string;
  expiresAt: string;
  holderName: string;
}

export interface Account {
  holderName: string;
  branch: string;
  account: string;
  balance: number;
}

export type EntryKind = 'PIX_OUT' | 'PIX_RETURN' | 'DEPOSIT';
export type EntryStatus = 'PENDING_NOTICE' | 'SETTLED' | 'RETURNED';
export type ReturnReason =
  | 'CHARGE_EXPIRED'
  | 'CHARGE_NOT_PENDING'
  | 'AMOUNT_MISMATCH'
  | 'UNKNOWN_CODE'
  | 'RECEIVER_UNAVAILABLE'
  | 'REJECTED';

export interface Entry {
  id: string;
  kind: EntryKind;
  amount: number;
  counterparty?: string | null;
  description?: string | null;
  status: EntryStatus;
  returnReason?: ReturnReason | null;
  endToEndId?: string | null;
  createdAt: string;
}

export interface StatementPage {
  items: Entry[];
  total: number;
}

export interface PixPreview {
  receiverName: string;
  amount: number;
  expiresAt?: string | null;
  description?: string | null;
}

export interface PixPayment {
  endToEndId: string;
  status: EntryStatus;
  receiverName: string;
  amount: number;
  description?: string | null;
  createdAt: string;
  returnReason?: ReturnReason | null;
}
