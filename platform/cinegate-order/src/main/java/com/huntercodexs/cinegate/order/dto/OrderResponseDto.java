package com.huntercodexs.cinegate.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Order Response")
public class OrderResponseDto {
    @Schema(description = "Public id (UUID, spec 025)")
    private String id;
    private String userId;
    private String partnerId;
    private String showtimeId;
    private String movieTitle;
    private LocalDateTime startsAt;
    private List<String> seats;
    @Schema(description = "Full price (INTEIRA) of one seat (BRL)", example = "32.00")
    private BigDecimal unitPrice;
    @Schema(description = "Ticket types offered in the showtime (prices defined by the partner)")
    private List<TicketTypeDto> ticketTypes;
    @Schema(description = "Ticket type of every seat (after PUT /orders/{id}/tickets)")
    private List<OrderItemDto> items;
    @Schema(description = "Sum of the item prices (BRL); null until the ticket types are chosen", example = "48.00")
    private BigDecimal total;
    @Schema(description = "Seat reservation in the partner system")
    private String reservationCode;
    @Schema(description = "End of the seat reservation (UTC): confirm and pay before it")
    private LocalDateTime expiresAt;
    private LocalDateTime confirmedAt;
    @Schema(example = "PAID", allowableValues = {"RESERVED", "CONFIRMED", "PAYMENT_PENDING", "PAID", "CANCELED", "REFUNDED"})
    private String status;
    @Schema(description = "CANCELED only", allowableValues = {"CUSTOMER", "PAYMENT_REFUSED", "EXPIRED",
            "PARTNER_RELEASED", "SHOWTIME_CANCELED", "RESERVATION_LOST"})
    private String cancelReason;
    @Schema(description = "Payment in CINEGATE-PAYMENT (after POST /orders/{id}/pay)")
    private String paymentId;
    @Schema(description = "PIX to pay (PAYMENT_PENDING only)")
    private PixDto pix;
    @Schema(description = "Refund requested to CINEGATE-PAYMENT (RESERVATION_LOST, REFUNDED or a PIX paid late)")
    private LocalDateTime refundRequestedAt;
    @Schema(description = "Refund done by CINEGATE-PAYMENT; null while pending (retried by the reconciliation)")
    private LocalDateTime refundedAt;
    @Schema(description = "Invoice issued by CINEGATE-INVOICE (PAID only)", example = "SIM-2026-7F3A9C21")
    private String invoiceNumber;
    @Schema(description = "One ticket per seat (PAID only)")
    private List<TicketDto> tickets;
    @Schema(description = "Spec 016: name and CPF of the customer on the invoice (chosen on the confirmation)")
    private boolean documentOnInvoice;
    @Schema(description = "Tickets e-mailed to the buyer by CINEGATE-MAILER")
    private boolean ticketsSent;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
