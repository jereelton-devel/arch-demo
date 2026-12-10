package com.huntercodexs.banksimulator.domain;

/**
 * Status of a statement line. A PIX sent starts PENDING_NOTICE (debited, the receiver not told yet) and ends SETTLED
 * (the receiver accepted it) or RETURNED (the receiver refused it or never answered: the money came back). Deposits
 * and returns are SETTLED at once.
 */
public enum EntryStatus {
    PENDING_NOTICE, SETTLED, RETURNED;

    public boolean canChangeTo(EntryStatus target) {
        return this == PENDING_NOTICE && (target == SETTLED || target == RETURNED);
    }
}
