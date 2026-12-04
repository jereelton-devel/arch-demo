package com.huntercodexs.cinegate.partnerintegration.domain;

import lombok.Value;

@Value
public class Seat {
    SeatCode code;
    SeatStatus status;
    SeatKind kind;

    public Seat(SeatCode code, SeatStatus status, SeatKind kind) {
        this.code = code;
        this.status = status;
        this.kind = kind == null ? SeatKind.STANDARD : kind;
    }
}
