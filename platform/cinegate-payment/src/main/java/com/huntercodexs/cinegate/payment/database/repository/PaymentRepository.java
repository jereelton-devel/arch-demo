package com.huntercodexs.cinegate.payment.database.repository;

import com.huntercodexs.cinegate.payment.database.model.PaymentEntity;
import com.huntercodexs.cinegate.payment.domain.OrderId;
import com.huntercodexs.cinegate.payment.domain.PaymentMethod;
import com.huntercodexs.cinegate.payment.domain.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {

    Optional<PaymentEntity> findByPublicId(String publicId);

    boolean existsByOrderIdAndStatusIn(OrderId orderId, Collection<PaymentStatus> statuses);

    List<PaymentEntity> findByOrderIdOrderByIdAsc(OrderId orderId);

    List<PaymentEntity> findAllByOrderByIdAsc();

    List<PaymentEntity> findTop50ByMethodAndStatusAndExpiresAtLessThanEqualOrderByIdAsc(
            PaymentMethod method, PaymentStatus status, LocalDateTime now);

    List<PaymentEntity> findTop50ByMethodAndStatusAndCreatedAtLessThanEqualOrderByIdAsc(
            PaymentMethod method, PaymentStatus status, LocalDateTime createdBefore);
}
