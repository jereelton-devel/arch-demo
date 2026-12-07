package com.huntercodexs.cinegate.partnerintegration.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Partner event forwarded to CINEGATE-ORDER (POST .../internal/partner-events).
 */
@Getter
@Setter
@NoArgsConstructor
public class ForwardedPartnerEventDto {
    private String eventId;
    /*public id of the partner (spec 025)*/
    private String partnerId;
    private String type;
    private String showtimeId;
    private String reservationCode;
    private List<String> seats;
    private LocalDateTime occurredAt;
    /*CHARGE_* and INVOICE_* (specs 026 and 018)*/
    private Charge charge;

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Charge {
        private String chargeId;
        private String method;
        private BigDecimal amount;
        private String transactionId;
        private LocalDateTime paidAt;
        private String invoiceNumber;
    }
}
