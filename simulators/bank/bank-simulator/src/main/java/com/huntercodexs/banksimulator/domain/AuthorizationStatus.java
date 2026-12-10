package com.huntercodexs.banksimulator.domain;

/** Debit card authorization (spec 043): approved (debited) and, later, refunded by the merchant. */
public enum AuthorizationStatus {
    APPROVED, REFUNDED
}
