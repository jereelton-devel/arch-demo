package com.huntercodexs.cinegate.partnerintegration.domain;

import lombok.Value;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Address of the cinema of a partner (spec 036; one partner = one cinema until specs 008/029). Public data of the
 * cinema, not personal data. Validated on creation: postal code with 8 digits (kept as 00000-000), state (UF) with
 * 2 letters (upper case) and the other parts not blank.
 */
@Value
public class CinemaAddress {

    String postalCode;
    String street;
    String number;
    String district;
    String city;
    String state;

    public CinemaAddress(String postalCode, String street, String number, String district, String city, String state) {
        String digits = postalCode == null ? "" : postalCode.replaceAll("\\D", "");
        if (digits.length() != 8) {
            throw new IllegalArgumentException("postalCode");
        }
        String uf = state == null ? "" : state.trim().toUpperCase(Locale.ROOT);
        if (!uf.matches("[A-Z]{2}")) {
            throw new IllegalArgumentException("state");
        }
        this.postalCode = digits.substring(0, 5) + "-" + digits.substring(5);
        this.street = required(street, "street");
        this.number = required(number, "number");
        this.district = required(district, "district");
        this.city = required(city, "city");
        this.state = uf;
    }

    /** True when the address is in this city/state (case and accents ignored; null = any). */
    public boolean isIn(String city, String state) {
        return (city == null || normalize(city).equals(normalize(this.city)))
                && (state == null || state.trim().equalsIgnoreCase(this.state));
    }

    public static String normalize(String text) {
        return Normalizer.normalize(text.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static String required(String value, String name) {
        if (value == null || value.trim().isEmpty() || value.trim().length() > 120) {
            throw new IllegalArgumentException(name);
        }
        return value.trim();
    }
}
