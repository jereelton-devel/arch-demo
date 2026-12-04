package com.huntercodexs.archdemo.order.domain;

import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Seats chosen in one reservation: at least one, at most {@link #MAX_SEATS}, no repetition.
 */
@EqualsAndHashCode
public final class SeatSelection {

    public static final int MAX_SEATS = 10;
    private static final String SEPARATOR = ",";

    private final List<SeatCode> seats;

    private SeatSelection(List<SeatCode> seats) {
        if (seats.isEmpty() || seats.size() > MAX_SEATS) {
            throw new IllegalArgumentException("choose from 1 to " + MAX_SEATS + " seats");
        }
        if (new LinkedHashSet<>(seats).size() != seats.size()) {
            throw new IllegalArgumentException("repeated seat in " + seats);
        }
        this.seats = Collections.unmodifiableList(new ArrayList<>(seats));
    }

    public static SeatSelection of(List<String> seats) {
        if (seats == null) {
            throw new IllegalArgumentException("seats are required");
        }
        return new SeatSelection(seats.stream().map(SeatCode::of).collect(Collectors.toList()));
    }

    /** Parses the text produced by {@link #asText()}. */
    public static SeatSelection parse(String text) {
        return of(Arrays.asList(text.split(SEPARATOR)));
    }

    public List<SeatCode> seats() {
        return seats;
    }

    public int size() {
        return seats.size();
    }

    public List<String> values() {
        return seats.stream().map(SeatCode::value).collect(Collectors.toList());
    }

    public String asText() {
        return String.join(SEPARATOR, values());
    }

    @Override
    public String toString() {
        return asText();
    }
}
