package com.huntercodexs.archdemo.partnersimulator.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Seat of a room: row letter + number, e.g. "F7".
 */
@EqualsAndHashCode
public final class SeatCode {

    private static final Pattern FORMAT = Pattern.compile("([A-Z])([1-9][0-9]?)");

    private final char row;
    private final int number;

    private SeatCode(char row, int number) {
        this.row = row;
        this.number = number;
    }

    public static SeatCode of(char row, int number) {
        return of(String.valueOf(row) + number);
    }

    public static SeatCode of(String value) {
        Matcher matcher = value == null ? null : FORMAT.matcher(value.trim().toUpperCase());
        if (matcher == null || !matcher.matches()) {
            throw new IllegalArgumentException("invalid seat: " + value);
        }
        return new SeatCode(matcher.group(1).charAt(0), Integer.parseInt(matcher.group(2)));
    }

    public char row() {
        return row;
    }

    public int number() {
        return number;
    }

    public String value() {
        return String.valueOf(row) + number;
    }

    @Override
    public String toString() {
        return value();
    }
}
