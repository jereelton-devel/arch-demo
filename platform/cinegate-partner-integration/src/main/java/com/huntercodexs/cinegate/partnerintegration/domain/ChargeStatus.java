package com.huntercodexs.cinegate.partnerintegration.domain;

/**
 * Status of the charge of a reservation in the partner system (spec 026).
 */
public enum ChargeStatus {
    PENDING, PAID, REFUSED, EXPIRED, REFUNDED
}
