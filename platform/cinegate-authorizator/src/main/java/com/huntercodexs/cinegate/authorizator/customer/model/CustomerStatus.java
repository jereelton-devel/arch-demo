package com.huntercodexs.cinegate.authorizator.customer.model;

/**
 * PENDING_VERIFICATION: created at sign-up, cannot log in until the email is verified (CINEGATE-USERS activates it).
 * ACTIVE: can log in. Temporary lock after wrong passwords is kept in lockedUntil, not in the status.
 */
public enum CustomerStatus {
    PENDING_VERIFICATION,
    ACTIVE
}
