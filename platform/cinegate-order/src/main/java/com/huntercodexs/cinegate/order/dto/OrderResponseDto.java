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
    @Schema(description = "Spec 026: where to pay the partner (PAYMENT_PENDING only)")
    private ChargeDto charge;
    @Schema(description = "Spec 026: proof of the payment told by the partner (paid orders, also a late payment)")
    private PaymentDto payment;
    @Schema(description = "Paid after the order ended (spec 026): the refund is asked to the partner")
    private LocalDateTime lateChargeAt;
    @Schema(description = "Refund asked to the partner (REFUNDED or a payment made late)")
    private LocalDateTime refundRequestedAt;
    @Schema(description = "Refund done by the partner; null while pending (asked again by the reconciliation)")
    private LocalDateTime refundedAt;
    @Schema(description = "Invoice issued by the partner (may arrive after the payment)", example = "NFP-7F3A9C21")
    private String invoiceNumber;
    @Schema(description = "The invoice of the partner (or its cancellation after a refund) did not arrive in time "
            + "(spec 018)")
    private boolean invoiceOverdue;
    @Schema(description = "When the partner canceled the invoice of the refunded charge (spec 018)")
    private LocalDateTime invoiceCanceledAt;
    @Schema(description = "Spec 033: end of the showtime told by the partner")
    private LocalDateTime endsAt;
    @Schema(description = "Spec 033: the customer accepted the late entry (bought after the showtime started)")
    private LocalDateTime lateEntryAcceptedAt;
    @Schema(description = "Spec 033: when the order became PAID in the platform (start of the cancellation window)")
    private LocalDateTime paidConfirmedAt;
    @Schema(description = "Spec 033: why the customer canceled the paid order", allowableValues = {"CHANGE_OF_PLANS",
            "WRONG_SHOWTIME", "WRONG_SEATS", "LATE_FOR_THE_SHOWTIME", "OTHER"})
    private String customerCancelReason;
    private String customerCancelComment;
    @Schema(description = "One ticket per seat (PAID only)")
    private List<TicketDto> tickets;
    @Schema(description = "Tickets e-mailed to the buyer by CINEGATE-MAILER")
    private boolean ticketsSent;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
