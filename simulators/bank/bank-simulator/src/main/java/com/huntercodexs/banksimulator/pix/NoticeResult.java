package com.huntercodexs.banksimulator.pix;

import com.huntercodexs.banksimulator.domain.ReturnReason;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** Answer of the receiver to a PIX notice: accepted, refused (the money returns) or no answer (send again). */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class NoticeResult {

    public enum Outcome { ACCEPTED, REFUSED, UNAVAILABLE }

    private final Outcome outcome;
    private final ReturnReason reason;

    public static NoticeResult accepted() {
        return new NoticeResult(Outcome.ACCEPTED, null);
    }

    public static NoticeResult refused(ReturnReason reason) {
        return new NoticeResult(Outcome.REFUSED, reason);
    }

    public static NoticeResult unavailable() {
        return new NoticeResult(Outcome.UNAVAILABLE, null);
    }
}
