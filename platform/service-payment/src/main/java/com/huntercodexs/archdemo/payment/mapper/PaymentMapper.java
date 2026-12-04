package com.huntercodexs.archdemo.payment.mapper;

import com.huntercodexs.archdemo.payment.database.model.PaymentEntity;
import com.huntercodexs.archdemo.payment.domain.*;
import com.huntercodexs.archdemo.payment.dto.PaymentEventDto;
import com.huntercodexs.archdemo.payment.dto.PaymentRequestDto;
import com.huntercodexs.archdemo.payment.dto.PaymentResponseDto;

public final class PaymentMapper {

    private PaymentMapper() {
    }

    public static Charge toCharge(PaymentRequestDto request) {
        return new Charge(
                OrderId.of(request.getOrderId()),
                Money.of(request.getAmount()),
                PaymentMethod.valueOf(request.getMethod()),
                request.getCardToken() == null ? null : CardToken.of(request.getCardToken()),
                request.getExpiresAt());
    }

    public static PaymentEventDto toEvent(PaymentEntity entity) {
        PaymentEventDto event = new PaymentEventDto();
        event.setPaymentId(entity.getId());
        event.setOrderId(entity.getOrderId().value());
        event.setStatus(entity.getStatus().name());
        event.setTransactionId(entity.getTransactionId());
        event.setRefusalReason(entity.getRefusalReason());
        event.setSettledAt(entity.getSettledAt());
        return event;
    }

    public static PaymentResponseDto toResponse(PaymentEntity entity) {
        PaymentResponseDto response = new PaymentResponseDto();
        response.setId(entity.getId());
        response.setOrderId(entity.getOrderId().value());
        response.setAmount(entity.getAmount().amount());
        response.setMethod(entity.getMethod().name());
        response.setStatus(entity.getStatus().name());
        response.setTransactionId(entity.getTransactionId());
        response.setRefusalReason(entity.getRefusalReason());
        response.setPixQrCode(entity.getPixQrCode());
        response.setExpiresAt(entity.getExpiresAt());
        response.setSettledAt(entity.getSettledAt());
        response.setRefundId(entity.getRefundId());
        response.setRefundedAt(entity.getRefundedAt());
        response.setCreatedAt(entity.getCreatedAt());
        return response;
    }
}
