package com.huntercodexs.archdemo.partnerintegration.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Showtime identifier given by the partner system (each partner has its own format).
 */
@EqualsAndHashCode
public final class ShowtimeId {

    public static final String FORMAT = "[A-Za-z0-9-]{1,40}";
    private static final Pattern PATTERN = Pattern.compile(FORMAT);

    private final String value;

    private ShowtimeId(String value) {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid showtime id: " + value);
        }
        this.value = value;
    }

    public static ShowtimeId of(String value) {
        return new ShowtimeId(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
