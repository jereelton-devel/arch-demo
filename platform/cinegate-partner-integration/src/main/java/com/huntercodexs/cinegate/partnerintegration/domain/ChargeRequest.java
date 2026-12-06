package com.huntercodexs.cinegate.partnerintegration.domain;

import lombok.Value;

import java.time.LocalDateTime;

/**
 * What the platform sends to ask a charge (spec 026, R2): reservation code, amount, method and deadline only.
 */
@Value
public class ChargeRequest {
    Money amount;
    ChargeMethod method;
    LocalDateTime expiresAt;
}
