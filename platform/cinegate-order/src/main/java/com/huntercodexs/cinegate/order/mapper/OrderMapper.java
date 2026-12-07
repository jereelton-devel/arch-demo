package com.huntercodexs.cinegate.order.mapper;

import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.domain.OrderStatus;
import com.huntercodexs.cinegate.order.dto.*;

import java.util.stream.Collectors;

public final class OrderMapper {

    private OrderMapper() {
    }

    public static OrderResponseDto toResponse(OrderEntity entity) {
        OrderResponseDto response = new OrderResponseDto();
        response.setId(entity.getPublicId());
        response.setUserId(entity.getUserId().value());
        response.setPartnerId(entity.getPartnerId().value());
        response.setShowtimeId(entity.getShowtimeId().value());
        response.setMovieTitle(entity.getMovieTitle());
        response.setStartsAt(entity.getStartsAt());
        response.setSeats(entity.getSeats().values());
        response.setUnitPrice(entity.getUnitPrice().amount());
        response.setTicketTypes(entity.getTicketTypes().stream()
                .map(type -> new TicketTypeDto(type.getCode().value(), type.getLabel(), type.getPrice().amount()))
                .collect(Collectors.toList()));
        response.setItems(entity.getItems().stream()
                .map(item -> new OrderItemDto(item.getSeat().value(), item.getTicketType().value(), item.getPrice().amount()))
                .collect(Collectors.toList()));
        response.setTotal(entity.getTotal() == null ? null : entity.getTotal().amount());
        response.setReservationCode(entity.getReservationCode().value());
        response.setExpiresAt(entity.getExpiresAt());
        response.setConfirmedAt(entity.getConfirmedAt());
        response.setStatus(entity.getStatus().name());
        response.setCancelReason(entity.getCancelReason() == null ? null : entity.getCancelReason().name());
        if (entity.getStatus() == OrderStatus.PAYMENT_PENDING && entity.getChargeMethod() != null) {
            response.setCharge(new ChargeDto(entity.getChargeMethod().name(), entity.getCheckoutUrl(),
                    entity.getPixQrCode(), entity.getChargeExpiresAt()));
        }
        if (entity.getTransactionId() != null) {
            response.setPayment(new PaymentDto(entity.getChargeMethod() == null ? null : entity.getChargeMethod().name(),
                    entity.getTransactionId(), entity.getPaidAt(),
                    entity.getTotal() == null ? null : entity.getTotal().amount()));
        }
        response.setLateChargeAt(entity.getLateChargeAt());
        response.setRefundRequestedAt(entity.getRefundRequestedAt());
        response.setRefundedAt(entity.getRefundedAt());
        response.setInvoiceNumber(entity.getInvoiceNumber() == null ? null : entity.getInvoiceNumber().value());
        response.setInvoiceOverdue(entity.isInvoiceOverdue());
        response.setEndsAt(entity.getEndsAt());
        response.setLateEntryAcceptedAt(entity.getLateEntryAcceptedAt());
        response.setPaidConfirmedAt(entity.getPaidConfirmedAt());
        response.setCustomerCancelReason(entity.getCustomerCancelReason() == null ? null
                : entity.getCustomerCancelReason().name());
        response.setCustomerCancelComment(entity.getCustomerCancelComment());
        response.setInvoiceCanceledAt(entity.getInvoiceCanceledAt());
        response.setTickets(entity.getTickets().stream()
                .map(ticket -> new TicketDto(ticket.getSeat().value(), ticket.getCode().value()))
                .collect(Collectors.toList()));
        response.setTicketsSent(entity.isTicketsSent());
        response.setCreatedAt(entity.getCreatedAt());
        response.setUpdatedAt(entity.getUpdatedAt());
        return response;
    }
}
