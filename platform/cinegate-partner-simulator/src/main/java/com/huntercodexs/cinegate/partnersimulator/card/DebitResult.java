package com.huntercodexs.cinegate.partnersimulator.card;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** Answer of the bank of the card to a debit (spec 043): the authorization code, or the reason of the decline. */
@Getter
@AllArgsConstructor
public class DebitResult {

    private final String authorizationCode;
    private final String declineReason;

    public static DebitResult approved(String authorizationCode) {
        return new DebitResult(authorizationCode, null);
    }

    public static DebitResult declined(String reason) {
        return new DebitResult(null, reason);
    }

    public boolean isApproved() {
        return authorizationCode != null;
    }
}
