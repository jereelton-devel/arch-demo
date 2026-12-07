package com.huntercodexs.cinegate.partnerintegration.domain;

import lombok.Value;

import java.time.LocalDateTime;

/**
 * Charge of a reservation in the platform contract (spec 026). The customer pays in the partner environment:
 * checkoutUrl (card) or pixQrCode (PIX). No personal data of the payer.
 */
@Value
public class Charge {
    String chargeId;
    ReservationCode reservationCode;
    ChargeMethod method;
    Money amount;
    ChargeStatus status;
    String checkoutUrl;
    String pixQrCode;
    LocalDateTime expiresAt;
    String transactionId;
    LocalDateTime paidAt;
    LocalDateTime refundedAt;
    String invoiceNumber;
    /*the partner canceled the invoice of the refunded charge (spec 018, R4)*/
    LocalDateTime invoiceCanceledAt;
}
