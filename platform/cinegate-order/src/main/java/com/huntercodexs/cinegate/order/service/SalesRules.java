package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.domain.Showtime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Sale rules of a showtime (spec 033):
 * <ul>
 *   <li>sales close {@code close-before-end-minutes} (40) before the end of the showtime; a partner that does not
 *   tell the end only sells until the start (D6) -> 5025;</li>
 *   <li>after the start, the customer must accept the late entry (5026) and the room must have at least
 *   {@code min-free-ratio} (60%) of the seats AVAILABLE (5027);</li>
 *   <li>the charge ends at the reservation end or {@code pay-before-end-minutes} (30) before the end of the showtime,
 *   whichever comes first;</li>
 *   <li>a PAID order may be canceled by the customer up to {@code customer-cancel-window-minutes} (15) after the PAID
 *   confirmation (5028).</li>
 * </ul>
 */
@Slf4j
@Component
public class SalesRules {

    @Value("${order.sales.close-before-end-minutes:40}")
    long closeBeforeEndMinutes = 40;

    @Value("${order.sales.pay-before-end-minutes:30}")
    long payBeforeEndMinutes = 30;

    @Value("${order.late-sale.min-free-ratio:0.60}")
    double minFreeRatio = 0.60;

    @Value("${order.customer-cancel-window-minutes:15}")
    long customerCancelWindowMinutes = 15;

    /** Last moment to reserve: 40 min before the end, or the start when the end is unknown (D6). */
    public LocalDateTime salesCloseAt(LocalDateTime startsAt, LocalDateTime endsAt) {
        return endsAt == null ? startsAt : endsAt.minusMinutes(closeBeforeEndMinutes);
    }

    /**
     * Checks a new reservation; returns true when it is a late sale (the showtime already started), so the
     * acceptance is recorded in the order.
     */
    public boolean checkReservation(Showtime showtime, boolean lateEntryAccepted, LocalDateTime now) {
        if (!now.isBefore(salesCloseAt(showtime.getStartsAt(), showtime.getEndsAt()))) {
            throw new ApiException(ApiError.SALES_CLOSED);
        }
        if (now.isBefore(showtime.getStartsAt())) {
            return false;
        }
        if (!lateEntryAccepted) {
            throw new ApiException(ApiError.LATE_ENTRY_NOT_ACCEPTED);
        }
        if (showtime.freeRatio() < minFreeRatio) {
            log.info("Late sale refused for showtime " + showtime.getId() + ": " + showtime.getAvailableSeats() + "/"
                    + showtime.getTotalSeats() + " seats available");
            throw new ApiException(ApiError.ROOM_TOO_FULL_FOR_LATE_SALE);
        }
        return true;
    }

    /** Deadline of the charge asked to the partner: the reservation end or 30 min before the end of the showtime. */
    public LocalDateTime chargeDeadline(OrderEntity order) {
        LocalDateTime deadline = order.getExpiresAt();
        if (order.getEndsAt() != null) {
            LocalDateTime lastPayment = order.getEndsAt().minusMinutes(payBeforeEndMinutes);
            if (deadline == null || lastPayment.isBefore(deadline)) {
                deadline = lastPayment;
            }
        }
        return deadline;
    }

    /**
     * Before asking the charge: no payment window left -> 5025; showtime started and the late entry not accepted yet
     * (reserved before the start, D5) -> needs lateEntryAccepted in the payment (5026).
     */
    public void checkPayment(OrderEntity order, boolean lateEntryAccepted, LocalDateTime now) {
        LocalDateTime deadline = chargeDeadline(order);
        if (order.getEndsAt() != null && deadline != null && !now.isBefore(deadline)) {
            throw new ApiException(ApiError.SALES_CLOSED);
        }
        if (now.isBefore(order.getStartsAt()) || order.getLateEntryAcceptedAt() != null) {
            return;
        }
        if (!lateEntryAccepted) {
            throw new ApiException(ApiError.LATE_ENTRY_NOT_ACCEPTED);
        }
        order.acceptLateEntry(now);
    }

    /** A PAID order may be canceled by the customer within the window after the PAID confirmation (D1, D4). */
    public void checkCustomerCancel(OrderEntity order, LocalDateTime now) {
        LocalDateTime start = order.cancelWindowStart();
        if (start == null || !now.isBefore(start.plusMinutes(customerCancelWindowMinutes))) {
            throw new ApiException(ApiError.CANCEL_WINDOW_OVER);
        }
    }
}
