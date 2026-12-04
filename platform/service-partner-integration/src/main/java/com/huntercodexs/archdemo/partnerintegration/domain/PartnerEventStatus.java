package com.huntercodexs.archdemo.partnerintegration.domain;

/**
 * PENDING (received, not yet delivered to SERVICE-ORDER) -> FORWARDED, or FAILED after the maximum attempts.
 */
public enum PartnerEventStatus {
    PENDING, FORWARDED, FAILED
}
