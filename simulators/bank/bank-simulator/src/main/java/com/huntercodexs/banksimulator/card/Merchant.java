package com.huntercodexs.banksimulator.card;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** Merchant accredited to ask debit card authorizations (spec 043): the cinema. */
@Getter
@AllArgsConstructor
public class Merchant {
    private final String id;
    private final String name;
    private final String secret;
}
