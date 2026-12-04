package com.huntercodexs.archdemo.order.database.repository;

import com.huntercodexs.archdemo.order.database.model.OrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.huntercodexs.archdemo.order.domain.*;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {

    List<OrderEntity> findByUserIdOrderByIdAsc(UserId userId);

    List<OrderEntity> findAllByOrderByIdAsc();

    Optional<OrderEntity> findByOrderKey(OrderKey orderKey);

    List<OrderEntity> findByPartnerIdAndReservationCode(PartnerId partnerId, ReservationCode reservationCode);

    List<OrderEntity> findByPartnerIdAndShowtimeId(PartnerId partnerId, ShowtimeId showtimeId);

    /*reconciliation: open orders whose reservation is over*/
    List<OrderEntity> findByStatusInAndExpiresAtLessThanEqual(Collection<OrderStatus> statuses, LocalDateTime now);

    List<OrderEntity> findByStatusAndUpdatedAtLessThanEqual(OrderStatus status, LocalDateTime updatedBefore);

    List<OrderEntity> findByRefundRequestedAtIsNotNullAndRefundedAtIsNull();
}
