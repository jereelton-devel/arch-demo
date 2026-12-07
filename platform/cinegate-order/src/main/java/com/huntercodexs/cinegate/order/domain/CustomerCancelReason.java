package com.huntercodexs.cinegate.order.domain;

/**
 * Why the customer canceled a paid order (spec 033, D2). Kept only in the platform (never sent to the partner);
 * OTHER needs a comment.
 */
public enum CustomerCancelReason {
    CHANGE_OF_PLANS, WRONG_SHOWTIME, WRONG_SEATS, LATE_FOR_THE_SHOWTIME, OTHER;

    public static final String PATTERN = "CHANGE_OF_PLANS|WRONG_SHOWTIME|WRONG_SEATS|LATE_FOR_THE_SHOWTIME|OTHER";
}
