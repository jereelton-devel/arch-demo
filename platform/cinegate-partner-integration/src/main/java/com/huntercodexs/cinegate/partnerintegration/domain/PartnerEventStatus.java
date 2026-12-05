package com.huntercodexs.cinegate.partnerintegration.domain;

/**
 * PENDING (received, not yet delivered to CINEGATE-ORDER) -> FORWARDED, or FAILED after the maximum attempts.
 */
public enum PartnerEventStatus {
    PENDING, FORWARDED, FAILED
}
