package com.huntercodexs.banksimulator.domain;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.regex.Pattern;

/**
 * Numbers of the virtual debit card (spec 043): number = BIN of the bank + random digits + Luhn digit (16 digits),
 * expiry MM/YY, CVV with 3 digits. The bank keeps only HMACs of the number and of the CVV.
 */
public final class CardNumbers {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern EXPIRY = Pattern.compile("(0[1-9]|1[0-2])/(\\d{2})");
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private CardNumbers() {
    }

    public static String newNumber(String bin) {
        StringBuilder number = new StringBuilder(bin);
        while (number.length() < 15) {
            number.append(RANDOM.nextInt(10));
        }
        return number.append(luhnDigit(number.toString())).toString();
    }

    public static String newCvv() {
        return String.format("%03d", RANDOM.nextInt(1000));
    }

    /** Valid until the end of the month, years after today. */
    public static String expiryFrom(LocalDate today, int years) {
        YearMonth month = YearMonth.from(today).plusYears(years);
        return String.format("%02d/%02d", month.getMonthValue(), month.getYear() % 100);
    }

    /** The card works until the last day of the month of the expiry. */
    public static boolean isExpired(String expiry, LocalDate today) {
        if (expiry == null || !EXPIRY.matcher(expiry).matches()) {
            return true;
        }
        String[] parts = expiry.split("/");
        YearMonth month = YearMonth.of(2000 + Integer.parseInt(parts[1]), Integer.parseInt(parts[0]));
        return month.isBefore(YearMonth.from(today));
    }

    /** Only the digits ("5067 9912-..." -> "506799..."). */
    public static String digits(String number) {
        return number == null ? "" : number.replaceAll("[\\s-]", "");
    }

    public static boolean luhn(String digits) {
        if (digits == null || !digits.matches("\\d{13,19}")) {
            return false;
        }
        return luhnDigit(digits.substring(0, digits.length() - 1)) == digits.charAt(digits.length() - 1) - '0';
    }

    /** Authorization code given to the merchant (10 characters, no ambiguous ones). */
    public static String newAuthorizationCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            code.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return code.toString();
    }

    public static String hmac(String secret, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private static int luhnDigit(String partial) {
        int sum = 0;
        boolean twice = true;
        for (int i = partial.length() - 1; i >= 0; i--) {
            int d = partial.charAt(i) - '0';
            if (twice) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            twice = !twice;
        }
        return (10 - sum % 10) % 10;
    }
}
