package com.huntercodexs.cinegate.order.database.model;

import com.huntercodexs.cinegate.order.domain.PublicId;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.converter.*;
import com.huntercodexs.cinegate.order.domain.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Ticket order of an end user. userId, partnerId and paymentId reference other services (no foreign key: each
 * service owns its database); the showtime data and its ticket types are copied when the order is created.
 * Life cycle in {@link OrderStatus}: reserve -> choose ticket types -> confirm -> pay (card or PIX) -> tickets and
 * invoice, or cancel. No status setter: every change goes through a transition below.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "orders")
@Table(name = "orders",
        indexes = {@Index(name = "idx_orders_user", columnList = "userId"),
                @Index(name = "idx_orders_status", columnList = "status")},
        uniqueConstraints = {@UniqueConstraint(name = "uk_orders_public_id", columnNames = "publicId"),
                @UniqueConstraint(name = "uk_orders_order_key", columnNames = "orderKey")})
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*Spec 025: the only id that leaves this database*/
    @Column(nullable = false, length = 36, updatable = false)
    private String publicId = PublicId.newId();

    /*nullable in the database: orders created before spec 003 have no key*/
    @Convert(converter = OrderKeyConverter.class)
    @Column(length = 64)
    private OrderKey orderKey;

    @Convert(converter = UserIdConverter.class)
    @Column(nullable = false, length = 36)
    private UserId userId;

    @Convert(converter = PartnerIdConverter.class)
    @Column(nullable = false, length = 36)
    private PartnerId partnerId;

    @Convert(converter = ShowtimeIdConverter.class)
    @Column(nullable = false, length = 40)
    private ShowtimeId showtimeId;

    @Column(nullable = false, length = 160)
    private String movieTitle;

    @Column(nullable = false)
    private LocalDateTime startsAt;

    @Convert(converter = SeatSelectionConverter.class)
    @Column(nullable = false, length = 60)
    private SeatSelection seats;

    /*full price (INTEIRA) of one seat*/
    @Convert(converter = MoneyConverter.class)
    @Column(nullable = false, precision = 10, scale = 2)
    private Money unitPrice;

    /*sum of the item prices; null until the ticket types are chosen*/
    @Convert(converter = MoneyConverter.class)
    @Column(precision = 10, scale = 2)
    private Money total;

    @Convert(converter = ReservationCodeConverter.class)
    @Column(nullable = false, length = 64)
    private ReservationCode reservationCode;

    /*end of the seat reservation in the partner (UTC); null for orders created before spec 003*/
    private LocalDateTime expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CancelReason cancelReason;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_ticket_types", joinColumns = @JoinColumn(name = "orderId"))
    @OrderColumn(name = "position")
    private List<OfferedTicketType> ticketTypes = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "orderId"))
    @OrderColumn(name = "position")
    private List<OrderItem> items = new ArrayList<>();

    private LocalDateTime confirmedAt;

    @Convert(converter = PaymentIdConverter.class)
    @Column(length = 36)
    private PaymentId paymentId;

    /*PIX only: payload to pay and until when*/
    @Column(length = 200)
    private String pixQrCode;

    private LocalDateTime pixExpiresAt;

    @Convert(converter = InvoiceNumberConverter.class)
    @Column(length = 30)
    private InvoiceNumber invoiceNumber;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_tickets", joinColumns = @JoinColumn(name = "orderId"))
    @OrderColumn(name = "position")
    private List<Ticket> tickets = new ArrayList<>();

    @Column(nullable = false)
    private boolean ticketsSent;

    /*spec 016: "CPF na nota" chosen by the customer on the confirmation (changeable until the payment)*/
    @Column(nullable = false, columnDefinition = "bit(1) not null default b'0'")
    private boolean documentOnInvoice;

    /*refund requested to CINEGATE-PAYMENT (reservation lost, late PIX, showtime canceled) and when it was done*/
    private LocalDateTime refundRequestedAt;

    private LocalDateTime refundedAt;

    /*optimistic lock: callbacks, reconciliation and the customer may change the same order at the same time*/
    @Version
    @Column(nullable = false)
    private long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public static OrderEntity reserve(UserId userId, PartnerId partnerId, Showtime showtime, Reservation reservation,
                                      OrderKey orderKey, LocalDateTime now) {
        OrderEntity order = new OrderEntity();
        order.orderKey = orderKey;
        order.userId = userId;
        order.partnerId = partnerId;
        order.showtimeId = showtime.getId();
        order.movieTitle = showtime.getMovieTitle();
        order.startsAt = showtime.getStartsAt();
        order.seats = reservation.getSeats();
        order.unitPrice = showtime.getPrice();
        order.reservationCode = reservation.getCode();
        order.expiresAt = reservation.getExpiresAt();
        order.status = OrderStatus.RESERVED;
        showtime.getTicketTypes().forEach(type -> order.ticketTypes.add(new OfferedTicketType(type)));
        order.createdAt = now;
        order.updatedAt = now;
        return order;
    }

    /**
     * Ticket type of every seat (can be repeated while RESERVED). quantity must be the number of seats; every seat of
     * the order needs exactly one type offered in the showtime. The total is the sum of the type prices.
     */
    public void chooseTickets(int quantity, List<ItemChoice> choices, LocalDateTime now) {
        if (status != OrderStatus.RESERVED) {
            throw stateError(ApiError.ORDER_NOT_EDITABLE);
        }
        if (quantity != seats.size()) {
            throw new ApiException(ApiError.QUANTITY_MISMATCH,
                    ApiError.QUANTITY_MISMATCH.getMessage() + " [" + seats.size() + "]");
        }
        Map<SeatCode, TicketTypeCode> bySeat = new LinkedHashMap<>();
        for (ItemChoice choice : choices) {
            if (!seats.seats().contains(choice.getSeat()) || bySeat.put(choice.getSeat(), choice.getTicketType()) != null) {
                throw invalidType("seat " + choice.getSeat());
            }
        }
        if (bySeat.size() != seats.size()) {
            throw invalidType("missing seats");
        }
        List<OrderItem> chosen = new ArrayList<>();
        Money sum = Money.of("0");
        for (SeatCode seat : seats.seats()) {
            TicketTypeCode code = bySeat.get(seat);
            OfferedTicketType type = ticketTypes.stream().filter(offered -> offered.getCode().equals(code)).findFirst()
                    .orElseThrow(() -> invalidType("type " + code));
            chosen.add(new OrderItem(seat, code, type.getPrice()));
            sum = sum.plus(type.getPrice());
        }
        items.clear();
        items.addAll(chosen);
        total = sum;
        updatedAt = now;
    }

    /** Seats still held and the hold time is over (open orders only). */
    public boolean isExpired(LocalDateTime now) {
        return status.isOpen() && expiresAt != null && !now.isBefore(expiresAt);
    }

    /** RESERVED -> CONFIRMED (every seat with a type). Repeating it changes nothing (returns false). */
    public boolean confirm(LocalDateTime now) {
        if (status == OrderStatus.CONFIRMED) {
            return false;
        }
        if (status != OrderStatus.RESERVED) {
            throw stateError(ApiError.ORDER_NOT_EDITABLE);
        }
        if (items.size() != seats.size() || total == null) {
            throw new ApiException(ApiError.TICKET_TYPES_INCOMPLETE);
        }
        status = OrderStatus.CONFIRMED;
        confirmedAt = now;
        updatedAt = now;
        return true;
    }

    /**
     * "CPF na nota" (spec 016): chosen on the confirmation and changeable until the payment (RESERVED or CONFIRMED).
     * Returns whether it changed.
     */
    public boolean chooseDocumentOnInvoice(boolean choice, LocalDateTime now) {
        if (status != OrderStatus.RESERVED && status != OrderStatus.CONFIRMED) {
            throw stateError(ApiError.ORDER_NOT_EDITABLE);
        }
        if (documentOnInvoice == choice) {
            return false;
        }
        documentOnInvoice = choice;
        updatedAt = now;
        return true;
    }

    /** Only a CONFIRMED order can be paid; checked before charging the customer. */
    public void ensurePayable() {
        if (status != OrderStatus.CONFIRMED) {
            throw stateError(ApiError.ORDER_NOT_PAYABLE);
        }
    }

    /** Customer cancellation: only before paying. */
    public void cancel(LocalDateTime now) {
        if (!status.customerCanCancel()) {
            throw stateError(ApiError.ORDER_NOT_CANCELABLE);
        }
        changeTo(OrderStatus.CANCELED, now);
        cancelReason = CancelReason.CUSTOMER;
    }

    /** Cancellation decided by the platform (expiration, partner events, lost reservation). */
    public void cancelFor(CancelReason reason, LocalDateTime now) {
        if (!status.canChangeTo(OrderStatus.CANCELED)) {
            throw stateError(ApiError.ORDER_NOT_CANCELABLE);
        }
        changeTo(OrderStatus.CANCELED, now);
        cancelReason = reason;
    }

    /** PIX created: waiting for its settlement. */
    public void awaitPixPayment(PaymentId paymentId, String pixQrCode, LocalDateTime pixExpiresAt, LocalDateTime now) {
        changeTo(OrderStatus.PAYMENT_PENDING, now);
        this.paymentId = paymentId;
        this.pixQrCode = pixQrCode;
        this.pixExpiresAt = pixExpiresAt;
    }

    /** Payment approved (seats already confirmed in the partner): one ticket per seat. */
    public void markPaid(PaymentId paymentId, LocalDateTime now) {
        changeTo(OrderStatus.PAID, now);
        this.paymentId = paymentId;
        this.tickets.clear();
        for (SeatCode seat : seats.seats()) {
            tickets.add(new Ticket(seat, TicketCode.random()));
        }
    }

    /** Payment refused (seats already released in the partner). */
    public void refusePayment(PaymentId paymentId, LocalDateTime now) {
        changeTo(OrderStatus.CANCELED, now);
        this.paymentId = paymentId;
        this.cancelReason = CancelReason.PAYMENT_REFUSED;
    }

    /**
     * Payment approved but the seats could not be confirmed in the partner: CANCELED(RESERVATION_LOST) and refund.
     */
    public void loseReservation(PaymentId paymentId, LocalDateTime now) {
        cancelFor(CancelReason.RESERVATION_LOST, now);
        requestRefund(paymentId, now);
    }

    /** Showtime canceled by the partner after the payment: PAID -> REFUNDED (refund requested). */
    public void refundForCanceledShowtime(LocalDateTime now) {
        changeTo(OrderStatus.REFUNDED, now);
        requestRefund(paymentId, now);
    }

    /** Marks the payment to be refunded (also a PIX paid after the order was canceled). Idempotent. */
    public void requestRefund(PaymentId paymentId, LocalDateTime now) {
        if (this.paymentId == null) {
            this.paymentId = paymentId;
        }
        if (this.paymentId == null) {
            throw new IllegalStateException("refund without payment");
        }
        if (refundRequestedAt == null) {
            refundRequestedAt = now;
            updatedAt = now;
        }
    }

    public void refunded(LocalDateTime now) {
        if (refundRequestedAt == null) {
            throw new IllegalStateException("refund not requested");
        }
        if (refundedAt == null) {
            refundedAt = now;
            updatedAt = now;
        }
    }

    public boolean isRefundPending() {
        return refundRequestedAt != null && refundedAt == null;
    }

    public void attachInvoice(InvoiceNumber number, LocalDateTime now) {
        if (status != OrderStatus.PAID || invoiceNumber != null) {
            throw new IllegalStateException("invoice only once and only for a PAID order");
        }
        this.invoiceNumber = number;
        this.updatedAt = now;
    }

    public void markTicketsSent(LocalDateTime now) {
        if (status != OrderStatus.PAID) {
            throw new IllegalStateException("tickets only for a PAID order");
        }
        this.ticketsSent = true;
        this.updatedAt = now;
    }

    public Optional<OrderItem> item(SeatCode seat) {
        return items.stream().filter(item -> item.getSeat().equals(seat)).findFirst();
    }

    public Optional<OfferedTicketType> ticketType(TicketTypeCode code) {
        return ticketTypes.stream().filter(type -> type.getCode().equals(code)).findFirst();
    }

    public List<OfferedTicketType> getTicketTypes() {
        return Collections.unmodifiableList(ticketTypes);
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public List<Ticket> getTickets() {
        return Collections.unmodifiableList(tickets);
    }

    private void changeTo(OrderStatus target, LocalDateTime now) {
        if (!status.canChangeTo(target)) {
            throw stateError(target == OrderStatus.CANCELED ? ApiError.ORDER_NOT_CANCELABLE : ApiError.ORDER_NOT_PAYABLE);
        }
        status = target;
        updatedAt = now;
    }

    private ApiException stateError(ApiError error) {
        return new ApiException(error, error.getMessage() + " [" + status + "]");
    }

    private static ApiException invalidType(String detail) {
        return new ApiException(ApiError.INVALID_TICKET_TYPE, ApiError.INVALID_TICKET_TYPE.getMessage() + " [" + detail + "]");
    }
}
