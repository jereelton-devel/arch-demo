package com.huntercodexs.banksimulator.domain;

/** Line of the statement: a PIX sent, the money of a PIX returned, or a demo deposit. */
public enum EntryKind {
    PIX_OUT, PIX_RETURN, DEPOSIT
}
