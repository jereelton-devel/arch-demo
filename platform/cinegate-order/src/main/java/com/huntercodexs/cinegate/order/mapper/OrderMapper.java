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
        response.setPaymentId(entity.getPaymentId() == null ? null : entity.getPaymentId().value());
        if (entity.getStatus() == OrderStatus.PAYMENT_PENDING && entity.getPixQrCode() != null) {
            response.setPix(new PixDto(entity.getPixQrCode(), entity.getPixExpiresAt()));
        }
        response.setRefundRequestedAt(entity.getRefundRequestedAt());
        response.setRefundedAt(entity.getRefundedAt());
        response.setInvoiceNumber(entity.getInvoiceNumber() == null ? null : entity.getInvoiceNumber().value());
        response.setTickets(entity.getTickets().stream()
                .map(ticket -> new TicketDto(ticket.getSeat().value(), ticket.getCode().value()))
                .collect(Collectors.toList()));
        response.setTicketsSent(entity.isTicketsSent());
        response.setDocumentOnInvoice(entity.isDocumentOnInvoice());
        response.setCreatedAt(entity.getCreatedAt());
        response.setUpdatedAt(entity.getUpdatedAt());
        return response;
    }
}
