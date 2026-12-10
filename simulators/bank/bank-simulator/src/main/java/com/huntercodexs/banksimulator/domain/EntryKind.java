package com.huntercodexs.banksimulator.domain;

/**
 * Line of the statement: a PIX sent, the money of a PIX returned, a demo deposit, a purchase with the debit card or
 * its refund (spec 043).
 */
public enum EntryKind {
    PIX_OUT, PIX_RETURN, DEPOSIT, CARD_DEBIT, CARD_REFUND
}
