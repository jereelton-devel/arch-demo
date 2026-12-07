package com.huntercodexs.cinegate.order.database.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.huntercodexs.cinegate.order.domain.*;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {

    Optional<OrderEntity> findByPublicId(String publicId);

    List<OrderEntity> findByUserIdOrderByIdAsc(UserId userId);

    List<OrderEntity> findAllByOrderByIdAsc();

    /*spec 036: one page of the orders of a user (the sort comes in the Pageable)*/
    Page<OrderEntity> findByUserId(UserId userId, Pageable pageable);

    Optional<OrderEntity> findByOrderKey(OrderKey orderKey);

    List<OrderEntity> findByPartnerIdAndReservationCode(PartnerId partnerId, ReservationCode reservationCode);

    List<OrderEntity> findByPartnerIdAndShowtimeId(PartnerId partnerId, ShowtimeId showtimeId);

    /*reconciliation: open orders whose reservation is over*/
    List<OrderEntity> findByStatusInAndExpiresAtLessThanEqual(Collection<OrderStatus> statuses, LocalDateTime now);

    List<OrderEntity> findByStatusAndUpdatedAtLessThanEqual(OrderStatus status, LocalDateTime updatedBefore);

    List<OrderEntity> findByRefundRequestedAtIsNotNullAndRefundedAtIsNull();

    /*reconciliation (spec 018, R2): PAID orders whose tickets e-mail failed, below the attempt limit, quiet since*/
    List<OrderEntity> findByStatusAndTicketsSentFalseAndTicketsMailAttemptsLessThanAndUpdatedAtLessThanEqual(
            OrderStatus status, int maxAttempts, LocalDateTime quietSince);

    /*reconciliation (spec 018, R3/R4): paid without invoice, or refunded with an invoice not canceled yet; waiting
    since waitSince at least, not overdue, and not looked up after checkedBefore*/
    @Query("select o from orders o where o.invoiceOverdueAt is null"
            + " and ((o.status = :paid and o.invoiceNumber is null and o.paidAt <= :waitSince)"
            + " or (o.invoiceNumber is not null and o.invoiceCanceledAt is null and o.refundedAt <= :waitSince))"
            + " and (o.invoiceCheckedAt is null or o.invoiceCheckedAt <= :checkedBefore)")
    List<OrderEntity> findInvoicePending(@Param("paid") OrderStatus paid, @Param("waitSince") LocalDateTime waitSince,
                                         @Param("checkedBefore") LocalDateTime checkedBefore);
}
