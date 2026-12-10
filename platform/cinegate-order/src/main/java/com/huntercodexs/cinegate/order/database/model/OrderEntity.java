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
 * Ticket order of an end user. userId and partnerId reference other services (no foreign key: each service owns its
 * database); the showtime data and its ticket types are copied when the order is created. Life cycle in
 * {@link OrderStatus}: reserve -> choose ticket types -> confirm -> charge asked to the partner (spec 026) -> paid in
 * the partner environment -> tickets, or cancel. No status setter: every change goes through a transition below.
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

    /*spec 033: end of the showtime (sales close before it) and the late entry accepted by the customer*/
    private LocalDateTime endsAt;

    private LocalDateTime lateEntryAcceptedAt;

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

    /*spec 033: paid order canceled by the customer within the window (kept only here, never sent to the partner)*/
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private CustomerCancelReason customerCancelReason;

    @Column(length = 300)
    private String customerCancelComment;

    /*spec 033: when the order became PAID in the platform (start of the customer cancellation window)*/
    private LocalDateTime paidConfirmedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_ticket_types", joinColumns = @JoinColumn(name = "orderId"))
    @OrderColumn(name = "position")
    private List<OfferedTicketType> ticketTypes = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "orderId"))
    @OrderColumn(name = "position")
    private List<OrderItem> items = new ArrayList<>();

    private LocalDateTime confirmedAt;

    /*spec 026: charge asked to the partner; the customer pays in the partner environment*/
    @Convert(converter = ChargeIdConverter.class)
    @Column(length = 64)
    private ChargeId chargeId;

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private ChargeMethod chargeMethod;

    /*CREDIT_CARD and DEBIT_CARD (spec 043): partner checkout; PIX: partner payload (copia e cola)*/
    @Column(length = 512)
    private String checkoutUrl;

    @Column(length = 512)
    private String pixQrCode;

    private LocalDateTime chargeExpiresAt;

    /*proof of payment told by the partner (base of the symbolic receipt, spec 028)*/
    @Column(length = 64)
    private String transactionId;

    private LocalDateTime paidAt;

    /*paid after the order ended (spec 026, D3): the refund is asked to the partner*/
    private LocalDateTime lateChargeAt;

    @Convert(converter = InvoiceNumberConverter.class)
    @Column(length = 30)
    private InvoiceNumber invoiceNumber;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_tickets", joinColumns = @JoinColumn(name = "orderId"))
    @OrderColumn(name = "position")
    private List<Ticket> tickets = new ArrayList<>();

    @Column(nullable = false)
    private boolean ticketsSent;

    /*tickets e-mail attempts while not sent (spec 018, R2): the reconciliation stops at the limit*/
    @Column(nullable = false)
    private int ticketsMailAttempts;

    /*invoice follow-up (spec 018, R3/R4): last lookup in the partner, invoice (or its cancellation) overdue, and
    when the partner canceled the invoice of the refunded charge*/
    private LocalDateTime invoiceCheckedAt;

    private LocalDateTime invoiceOverdueAt;

    private LocalDateTime invoiceCanceledAt;

    /*refund asked to the partner (showtime canceled, late payment) and when the partner told it was done*/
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
        order.endsAt = showtime.getEndsAt();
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

    /** The customer accepted to buy with the showtime already started (spec 033). Kept once. */
    public void acceptLateEntry(LocalDateTime now) {
        if (lateEntryAcceptedAt == null) {
            this.lateEntryAcceptedAt = now;
            this.updatedAt = now;
        }
    }

    /** Start of the customer cancellation window: the PAID confirmation (orders paid before spec 033: paidAt). */
    public LocalDateTime cancelWindowStart() {
        return paidConfirmedAt != null ? paidConfirmedAt : paidAt;
    }

    /**
     * Paid order canceled by the customer within the window (spec 033): PAID -> REFUNDED, CUSTOMER, with the reason;
     * the refund is asked to the partner (pending until the partner refunds it).
     */
    public void cancelPaidByCustomer(CustomerCancelReason reason, String comment, LocalDateTime now) {
        if (reason == null) {
            throw new IllegalArgumentException("reason");
        }
        if (reason == CustomerCancelReason.OTHER && (comment == null || comment.trim().isEmpty())) {
            throw new IllegalArgumentException("comment required with OTHER");
        }
        if (status != OrderStatus.PAID) {
            throw stateError(ApiError.ORDER_NOT_CANCELABLE);
        }
        changeTo(OrderStatus.REFUNDED, now);
        this.cancelReason = CancelReason.CUSTOMER;
        this.customerCancelReason = reason;
        this.customerCancelComment = comment == null || comment.trim().isEmpty() ? null : comment.trim();
        requestRefund(now);
    }

    /** Cancellation decided by the platform (expiration, partner events, lost reservation). */
    public void cancelFor(CancelReason reason, LocalDateTime now) {
        if (!status.canChangeTo(OrderStatus.CANCELED)) {
            throw stateError(ApiError.ORDER_NOT_CANCELABLE);
        }
        changeTo(OrderStatus.CANCELED, now);
        cancelReason = reason;
    }

    /** Charge asked to the partner (spec 026): waiting for the customer to pay in the partner environment. */
    public void awaitCharge(PartnerCharge charge, LocalDateTime now) {
        changeTo(OrderStatus.PAYMENT_PENDING, now);
        this.chargeId = charge.getChargeId();
        this.chargeMethod = charge.getMethod();
        this.checkoutUrl = charge.getCheckoutUrl();
        this.pixQrCode = charge.getPixQrCode();
        this.chargeExpiresAt = charge.getExpiresAt();
    }

    /** The partner tells the charge is paid (seats already sold by the partner, D7): one ticket per seat. */
    public void markPaid(PartnerCharge charge, LocalDateTime now) {
        changeTo(OrderStatus.PAID, now);
        this.paidConfirmedAt = now;
        proofOfPayment(charge, now);
        this.tickets.clear();
        for (SeatCode seat : seats.seats()) {
            tickets.add(new Ticket(seat, TicketCode.random()));
        }
    }

    /**
     * Paid after the order ended (expired, refused, showtime canceled; spec 026, D3): the order stays as it is and
     * the refund is asked to the partner. Idempotent.
     */
    public void lateCharge(PartnerCharge charge, LocalDateTime now) {
        if (status != OrderStatus.CANCELED) {
            throw new IllegalStateException("late charge only for a CANCELED order");
        }
        if (lateChargeAt == null) {
            if (chargeId == null) {
                chargeId = charge.getChargeId();
                chargeMethod = charge.getMethod();
            }
            proofOfPayment(charge, now);
            lateChargeAt = now;
        }
        requestRefund(now);
    }

    /** Showtime canceled by the partner after the payment: PAID -> REFUNDED (refund asked to the partner). */
    public void refundForCanceledShowtime(LocalDateTime now) {
        changeTo(OrderStatus.REFUNDED, now);
        requestRefund(now);
    }

    /** The partner refunded a PAID order on its own (CHARGE_REFUNDED without a request): PAID -> REFUNDED. */
    public void refundedByThePartner(LocalDateTime now) {
        changeTo(OrderStatus.REFUNDED, now);
        requestRefund(now);
        refunded(now);
    }

    /** Marks the charge to be refunded by the partner. Idempotent. */
    public void requestRefund(LocalDateTime now) {
        if (chargeId == null) {
            throw new IllegalStateException("refund without charge");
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

    /** Invoice issued by the partner (spec 026, D1): kept once, for a paid order. Returns whether it changed. */
    public boolean attachInvoice(InvoiceNumber number, LocalDateTime now) {
        if (number == null || invoiceNumber != null || transactionId == null) {
            return false;
        }
        this.invoiceNumber = number;
        this.invoiceOverdueAt = null;
        this.updatedAt = now;
        return true;
    }

    /**
     * The partner canceled the invoice of the order (refunded charge, spec 018, R4). Only for the invoice the order
     * has and only once; returns whether it changed.
     */
    public boolean cancelInvoice(InvoiceNumber number, LocalDateTime canceledAt, LocalDateTime now) {
        if (number == null || invoiceNumber == null || !invoiceNumber.equals(number) || invoiceCanceledAt != null) {
            return false;
        }
        this.invoiceCanceledAt = canceledAt == null ? now : canceledAt;
        this.invoiceOverdueAt = null;
        this.updatedAt = now;
        return true;
    }

    /**
     * Something about the invoice of the partner is still missing (spec 018): a paid order without invoice, or a
     * refunded charge whose invoice was not canceled yet.
     */
    public boolean isInvoicePending() {
        boolean paidWithoutInvoice = status == OrderStatus.PAID && invoiceNumber == null;
        boolean refundedWithInvoice = invoiceNumber != null && refundedAt != null && invoiceCanceledAt == null;
        return paidWithoutInvoice || refundedWithInvoice;
    }

    /** Start of the wait for the invoice (payment) or for its cancellation (refund). */
    public LocalDateTime invoiceWaitSince() {
        return invoiceNumber == null ? paidAt : refundedAt;
    }

    /** The reconciliation read the charge in the partner looking for the invoice (bookkeeping only). */
    public void invoiceChecked(LocalDateTime now) {
        this.invoiceCheckedAt = now;
    }

    /** The invoice (or its cancellation) did not come in time: marked once, not looked up anymore. */
    public boolean markInvoiceOverdue(LocalDateTime now) {
        if (invoiceOverdueAt != null || !isInvoicePending()) {
            return false;
        }
        this.invoiceOverdueAt = now;
        this.updatedAt = now;
        return true;
    }

    public boolean isInvoiceOverdue() {
        return invoiceOverdueAt != null;
    }

    /**
     * Paid at or after the deadline of the charge (or of the reservation, if no charge was recorded): the partner did
     * not sell the seats (spec 026, D3), so the order cannot be completed.
     */
    public boolean isPaidLate(PartnerCharge charge) {
        LocalDateTime deadline = chargeExpiresAt != null ? chargeExpiresAt : expiresAt;
        return charge.getPaidAt() != null && deadline != null && !charge.getPaidAt().isBefore(deadline);
    }

    /** The order belongs to this charge of the partner (or no charge was recorded yet). */
    public boolean isCharge(ChargeId id) {
        return chargeId == null || id == null || chargeId.equals(id);
    }

    private void proofOfPayment(PartnerCharge charge, LocalDateTime now) {
        if (charge.getMethod() != null) {
            this.chargeMethod = charge.getMethod();
        }
        this.transactionId = charge.getTransactionId();
        this.paidAt = charge.getPaidAt() == null ? now : charge.getPaidAt();
        this.updatedAt = now;
    }

    public void markTicketsSent(LocalDateTime now) {
        if (status != OrderStatus.PAID) {
            throw new IllegalStateException("tickets only for a PAID order");
        }
        this.ticketsSent = true;
        this.updatedAt = now;
    }

    /** The tickets e-mail failed (spec 018, R2): one more attempt; returns the attempts so far. */
    public int ticketsMailFailed(LocalDateTime now) {
        if (status != OrderStatus.PAID || ticketsSent) {
            throw new IllegalStateException("tickets e-mail failure only for a PAID order not e-mailed");
        }
        this.ticketsMailAttempts++;
        this.updatedAt = now;
        return ticketsMailAttempts;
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
