package com.huntercodexs.cinegate.users.domain;

/**
 * Account of a user (spec 015). Users created by the operator CRUD are ACTIVE; self sign-up starts
 * PENDING_VERIFICATION until the email is verified.
 */
public enum AccountStatus {
    PENDING_VERIFICATION,
    ACTIVE
}
