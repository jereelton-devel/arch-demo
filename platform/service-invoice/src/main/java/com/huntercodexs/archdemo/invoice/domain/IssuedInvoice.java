package com.huntercodexs.archdemo.invoice.domain;

import lombok.Value;

/**
 * Answer of the invoice issuer: number and verification code of the invoice.
 */
@Value
public class IssuedInvoice {
    InvoiceNumber number;
    String verificationCode;
}
