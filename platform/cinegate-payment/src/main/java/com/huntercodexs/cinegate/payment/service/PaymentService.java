package com.huntercodexs.cinegate.payment.service;

import com.huntercodexs.cinegate.payment.domain.PublicId;
import com.huntercodexs.cinegate.payment.config.error.ApiError;
import com.huntercodexs.cinegate.payment.config.error.ApiException;
import com.huntercodexs.cinegate.payment.database.model.PaymentEntity;
import com.huntercodexs.cinegate.payment.database.repository.PaymentRepository;
import com.huntercodexs.cinegate.payment.domain.*;
import com.huntercodexs.cinegate.payment.dto.PaymentRequestDto;
import com.huntercodexs.cinegate.payment.dto.PaymentResponseDto;
import com.huntercodexs.cinegate.payment.event.OrderNotifier;
import com.huntercodexs.cinegate.payment.gateway.PaymentGateway;
import com.huntercodexs.cinegate.payment.mapper.PaymentMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Charges an order in the acquirer and records the attempt. An order has at most one approved or pending payment.
 * <ul>
 *   <li>card: answered at once (APPROVED or REFUSED);</li>
 *   <li>PIX: PENDING with the QR code; the settlement (acquirer) or the expiration (job) is notified to CINEGATE-ORDER;</li>
 *   <li>refund (internal, CINEGATE-ORDER): APPROVED -> REFUNDED, idempotent.</li>
 * </ul>
 */
@Slf4j
@Service
public class PaymentService {

    private static final List<PaymentStatus> BLOCKING = Arrays.asList(PaymentStatus.APPROVED, PaymentStatus.PENDING);

    @Autowired
    PaymentRepository repository;

    @Autowired
    PaymentGateway gateway;

    @Autowired
    OrderNotifier notifier;

    @Autowired
    Clock clock;

    public PaymentResponseDto pay(PaymentRequestDto request) {
        Charge charge = PaymentMapper.toCharge(request);
        LocalDateTime now = now();
        if (charge.getExpiresAt() != null && !charge.getExpiresAt().isAfter(now)) {
            throw new IllegalArgumentException("expiresAt must be in the future");
        }
        if (repository.existsByOrderIdAndStatusIn(charge.getOrderId(), BLOCKING)) {
            throw new ApiException(ApiError.ORDER_ALREADY_PAID);
        }
        GatewayResult result = charge.getMethod() == PaymentMethod.PIX ? gateway.createPix(charge) : gateway.charge(charge);
        return PaymentMapper.toResponse(repository.save(PaymentEntity.of(charge, result, now)));
    }

    /** Acquirer settlement of a PIX (simulated acquirer job, by internal id): CINEGATE-ORDER is notified. */
    public PaymentResponseDto settlePix(Long id, boolean paid) {
        return settle(findInternal(id), paid);
    }

    /** Demo endpoint: the same settlement, by the public id of the payment. */
    public PaymentResponseDto simulatePix(String publicId, boolean paid) {
        return settle(find(publicId), paid);
    }

    private PaymentResponseDto settle(PaymentEntity payment, boolean paid) {
        payment.settle(paid, now());
        return saveAndNotify(payment);
    }

    /** Expires a pending PIX whose QR code can no longer be paid. Returns false when it was not due. */
    public boolean expirePix(Long id) {
        PaymentEntity payment = findInternal(id);
        if (!payment.isDueToExpire(now())) {
            return false;
        }
        payment.expire(now());
        saveAndNotify(payment);
        return true;
    }

    public PaymentResponseDto refund(String id) {
        PaymentEntity payment = find(id);
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return PaymentMapper.toResponse(payment);
        }
        if (payment.getStatus() != PaymentStatus.APPROVED) {
            throw new ApiException(ApiError.NOT_REFUNDABLE);
        }
        String refundId = gateway.refund(payment.getTransactionId());
        payment.refund(refundId, now());
        log.info("Payment " + id + " of order " + payment.getOrderId() + " refunded: " + refundId);
        return PaymentMapper.toResponse(repository.save(payment));
    }

    public List<Long> duePixIds() {
        return repository.findTop50ByMethodAndStatusAndExpiresAtLessThanEqualOrderByIdAsc(PaymentMethod.PIX,
                PaymentStatus.PENDING, now()).stream().map(PaymentEntity::getId).collect(Collectors.toList());
    }

    public List<Long> pendingPixIdsCreatedBefore(LocalDateTime createdBefore) {
        return repository.findTop50ByMethodAndStatusAndCreatedAtLessThanEqualOrderByIdAsc(PaymentMethod.PIX,
                PaymentStatus.PENDING, createdBefore).stream().map(PaymentEntity::getId).collect(Collectors.toList());
    }

    public PaymentResponseDto get(String id) {
        return PaymentMapper.toResponse(find(id));
    }

    public List<PaymentResponseDto> list(String orderId) {
        List<PaymentEntity> payments = orderId == null
                ? repository.findAllByOrderByIdAsc()
                : repository.findByOrderIdOrderByIdAsc(OrderId.of(orderId));
        return payments.stream().map(PaymentMapper::toResponse).collect(Collectors.toList());
    }

    private PaymentResponseDto saveAndNotify(PaymentEntity payment) {
        PaymentEntity saved = repository.save(payment);
        log.info("PIX " + saved.getPublicId() + " of order " + saved.getOrderId() + ": " + saved.getStatus());
        notifier.notifyAsync(PaymentMapper.toEvent(saved));
        return PaymentMapper.toResponse(saved);
    }

    /*public id (spec 025): every id received through the API*/
    private PaymentEntity find(String publicId) {
        return repository.findByPublicId(publicId).orElseThrow(() -> new ApiException(ApiError.PAYMENT_NOT_FOUND));
    }

    /*internal id: only the jobs of this service, which list the due payments themselves*/
    private PaymentEntity findInternal(Long id) {
        return repository.findById(id).orElseThrow(() -> new ApiException(ApiError.PAYMENT_NOT_FOUND));
    }

    LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
