package com.huntercodexs.banksimulator.domain;

/** Debit card of an account (spec 043): only one ACTIVE or BLOCKED per account; a new card cancels the old one. */
public enum CardStatus {
    ACTIVE, BLOCKED, CANCELED
}
