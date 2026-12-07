package com.huntercodexs.cinegate.order.domain;

import lombok.AllArgsConstructor;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Charge of a reservation as the partner tells it (spec 026): the answer to the charge request, the status read by
 * the reconciliation or the data of a CHARGE_* / INVOICE_ISSUED event. Fields not told by the source are null.
 */
@Value
@AllArgsConstructor
public class PartnerCharge {

    public enum Status {
        PENDING, PAID, REFUSED, EXPIRED, REFUNDED
    }

    ChargeId chargeId;
    Status status;
    ChargeMethod method;
    String checkoutUrl;
    String pixQrCode;
    LocalDateTime expiresAt;
    String transactionId;
    LocalDateTime paidAt;
    InvoiceNumber invoiceNumber;
    /*the partner canceled the invoice of the refunded charge (spec 018, R4)*/
    LocalDateTime invoiceCanceledAt;

    /** Charge without a canceled invoice (the common case). */
    public PartnerCharge(ChargeId chargeId, Status status, ChargeMethod method, String checkoutUrl, String pixQrCode,
                         LocalDateTime expiresAt, String transactionId, LocalDateTime paidAt,
                         InvoiceNumber invoiceNumber) {
        this(chargeId, status, method, checkoutUrl, pixQrCode, expiresAt, transactionId, paidAt, invoiceNumber, null);
    }
}
