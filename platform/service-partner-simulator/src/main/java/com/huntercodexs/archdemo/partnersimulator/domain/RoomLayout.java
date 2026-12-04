package com.huntercodexs.archdemo.partnersimulator.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Rectangular room: rows A, B, C... with the same number of seats each; accessible seats in the last row.
 */
public final class RoomLayout {

    private static final int MAX_ROWS = 26;
    private static final int MAX_SEATS_PER_ROW = 99;

    private final int rows;
    private final int seatsPerRow;

    private RoomLayout(int rows, int seatsPerRow) {
        if (rows < 1 || rows > MAX_ROWS || seatsPerRow < 1 || seatsPerRow > MAX_SEATS_PER_ROW) {
            throw new IllegalArgumentException("invalid room layout: " + rows + "x" + seatsPerRow);
        }
        this.rows = rows;
        this.seatsPerRow = seatsPerRow;
    }

    public static RoomLayout of(int rows, int seatsPerRow) {
        return new RoomLayout(rows, seatsPerRow);
    }

    /**
     * Accessible seats are in the last row: seat 1 is a wheelchair space and seat 2 its companion seat.
     */
    public SeatKind kindOf(SeatCode code) {
        if (code.row() == (char) ('A' + rows - 1)) {
            if (code.number() == 1) {
                return SeatKind.WHEELCHAIR;
            }
            if (code.number() == 2 && seatsPerRow > 1) {
                return SeatKind.COMPANION;
            }
        }
        return SeatKind.STANDARD;
    }

    public List<SeatCode> seatCodes() {
        List<SeatCode> codes = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            for (int number = 1; number <= seatsPerRow; number++) {
                codes.add(SeatCode.of((char) ('A' + row), number));
            }
        }
        return codes;
    }
}
