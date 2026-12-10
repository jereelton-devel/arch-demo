package com.huntercodexs.cinegate.partnerintegration.domain;

/**
 * How the customer pays the partner (spec 026): card in the partner checkout or the partner PIX; DEBIT_CARD (spec
 * 043) is paid in the same checkout and authorized by the bank of the card.
 */
public enum ChargeMethod {
    PIX, CREDIT_CARD, DEBIT_CARD
}
