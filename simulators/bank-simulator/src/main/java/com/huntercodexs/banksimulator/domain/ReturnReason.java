package com.huntercodexs.banksimulator.domain;

/** Why the money of a PIX came back (the bank app shows a text for each one). */
public enum ReturnReason {
    CHARGE_EXPIRED, CHARGE_NOT_PENDING, AMOUNT_MISMATCH, UNKNOWN_CODE, RECEIVER_UNAVAILABLE, REJECTED
}
