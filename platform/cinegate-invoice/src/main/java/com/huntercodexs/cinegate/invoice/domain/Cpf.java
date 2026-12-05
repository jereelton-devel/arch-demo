package com.huntercodexs.cinegate.invoice.domain;

/**
 * Brazilian individual taxpayer id (CPF): 11 digits with two check digits. Accepts the formatted value
 * ("123.456.789-09") and keeps only the digits. Invalid values raise {@link IllegalArgumentException}. Same rules
 * as the Cpf of CINEGATE-USERS (spec 016: buyer of the invoice).
 */
public final class Cpf {

    private final String value;

    private Cpf(String value) {
        this.value = value;
    }

    public static Cpf of(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("CPF is required");
        }
        String trimmed = raw.trim();
        if (!trimmed.matches("[0-9]{11}|[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}")) {
            throw new IllegalArgumentException("CPF must have 11 digits");
        }
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.chars().distinct().count() == 1) {
            throw new IllegalArgumentException("Invalid CPF");
        }
        if (checkDigit(digits, 9) != digits.charAt(9) - '0' || checkDigit(digits, 10) != digits.charAt(10) - '0') {
            throw new IllegalArgumentException("Invalid CPF");
        }
        return new Cpf(digits);
    }

    public static boolean isValid(String raw) {
        try {
            of(raw);
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    /*Check digit at position "length" (9 or 10), computed from the previous digits*/
    private static int checkDigit(String digits, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += (digits.charAt(i) - '0') * (length + 1 - i);
        }
        int rest = (sum * 10) % 11;
        return rest == 10 ? 0 : rest;
    }

    public String value() {
        return value;
    }

    /*For responses and logs: only the middle digits ("***.456.789-**")*/
    public String masked() {
        return "***." + value.substring(3, 6) + "." + value.substring(6, 9) + "-**";
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Cpf && ((Cpf) other).value.equals(value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return masked();
    }
}
