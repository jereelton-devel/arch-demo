package com.huntercodexs.cinegate.order.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.dto.OrderCancelRequestDto;
import com.huntercodexs.cinegate.order.dto.OrderPaymentRequestDto;
import com.huntercodexs.cinegate.order.dto.OrderRequestDto;
import com.huntercodexs.cinegate.order.dto.OrderResponseDto;
import com.huntercodexs.cinegate.order.dto.OrderTicketsRequestDto;
import com.huntercodexs.cinegate.order.mapper.OrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Orchestrates the purchase through the ROUTER (spec 003):
 * <ol>
 *   <li>create: buyer (USERS) -> showtime and seat reservation with the order key as Idempotency-Key
 *   (PARTNER-INTEGRATION); the order keeps the reservation end (expiresAt) and the ticket types of the showtime;</li>
 *   <li>tickets: ticket type of every seat -> total;</li>
 *   <li>confirm: the reservation must still be alive (expiresAt and seats still RESERVED in the partner);</li>
 *   <li>pay: card -> approved: confirm the seats (PARTNER-INTEGRATION), tickets, invoice (INVOICE) and e-mail
 *   (MAILER); seats lost in the partner: refund, CANCELED(RESERVATION_LOST), 409 5018; refused: release the seats and
 *   cancel. PIX -> PAYMENT_PENDING with the QR code (settled by the callback of CINEGATE-PAYMENT).</li>
 * </ol>
 * An expired reservation found on any step cancels the order (EXPIRED, seats released) and answers 409 5013.
 * No @Transactional: remote calls must not hold a database transaction open. The order is saved after each step
 * that changes it.
 */
@Slf4j
@Service
public class OrderService {

    @Autowired
    OrderRepository repository;

    @Autowired
    UsersClient usersClient;

    @Autowired
    PartnerIntegrationClient partnerClient;

    @Autowired
    OrderEventService events;

    @Autowired
    OrderSettlement settlement;

    @Autowired
    SalesRules rules;

    /** idempotencyKey (optional): a repeated request with the same key returns the order already created. */
    public OrderResponseDto create(OrderRequestDto request, String idempotencyKey) {
        return create(request, idempotencyKey, null);
    }

    /**
     * customer (spec 015): the logged customer (X-Customer-Id) or null for operators. A customer buys for itself:
     * userId is optional and, when sent, must be the customer (403 5021). Operators must send userId.
     */
    public OrderResponseDto create(OrderRequestDto request, String idempotencyKey, UserId customer) {
        UserId userId = buyer(request.getUserId(), customer);
        PartnerId partnerId = PartnerId.of(request.getPartnerId());
        ShowtimeId showtimeId = ShowtimeId.of(request.getShowtimeId());
        SeatSelection seats = SeatSelection.of(request.getSeats());
        OrderKey key = idempotencyKey == null ? OrderKey.generate() : OrderKey.of(idempotencyKey);
        Optional<OrderEntity> existing = idempotencyKey == null ? Optional.empty() : repository.findByOrderKey(key);
        if (existing.isPresent()) {
            return OrderMapper.toResponse(sameRequest(existing.get(), userId, partnerId, showtimeId, seats));
        }
        usersClient.ensureUserExists(userId);
        Showtime showtime = partnerClient.showtime(partnerId, showtimeId);
        /*spec 033: sales window, late entry accepted and room free enough, before holding seats in the partner*/
        boolean lateSale = rules.checkReservation(showtime, Boolean.TRUE.equals(request.getLateEntryAccepted()), now());
        Reservation reservation = partnerClient.reserve(partnerId, showtimeId, seats, key);
        OrderEntity order = OrderEntity.reserve(userId, partnerId, showtime, reservation, key, now());
        if (lateSale) {
            order.acceptLateEntry(now());
        }
        try {
            return OrderMapper.toResponse(repository.save(order));
        } catch (DataIntegrityViolationException e) {
            /*the same request at the same time: the other one stored the order (same reservation in the partner)*/
            return repository.findByOrderKey(key)
                    .map(OrderMapper::toResponse)
                    .orElseThrow(() -> e);
        }
    }

    public OrderResponseDto chooseTickets(String id, OrderTicketsRequestDto request) {
        return chooseTickets(id, request, null);
    }

    public OrderResponseDto chooseTickets(String id, OrderTicketsRequestDto request, UserId customer) {
        OrderEntity order = find(id, customer);
        ensureAlive(order);
        List<ItemChoice> choices = request.getItems().stream()
                .map(item -> new ItemChoice(SeatCode.of(item.getSeat()), TicketTypeCode.of(item.getTicketType())))
                .collect(Collectors.toList());
        order.chooseTickets(request.getQuantity(), choices, now());
        return OrderMapper.toResponse(repository.save(order));
    }

    /** Locks the ticket types and the total. Repeating it on a CONFIRMED order changes nothing. */
    public OrderResponseDto confirm(String id) {
        return confirm(id, null);
    }

    public OrderResponseDto confirm(String id, UserId customer) {
        OrderEntity order = find(id, customer);
        if (order.getStatus() == OrderStatus.CONFIRMED) {
            return OrderMapper.toResponse(order);
        }
        ensureAlive(order);
        if (order.getStatus() == OrderStatus.RESERVED && order.getItems().size() == order.getSeats().size()) {
            Showtime showtime = partnerClient.showtime(order.getPartnerId(), order.getShowtimeId());
            if (!showtime.holds(order.getSeats())) {
                log.info("Order " + id + ": seats no longer reserved in the partner");
                throw expire(order);
            }
        }
        order.confirm(now());
        return OrderMapper.toResponse(repository.save(order));
    }

    public List<OrderResponseDto> list(String userId) {
        return list(userId, null);
    }

    /*A customer only lists its own orders (the userId filter is ignored)*/
    public List<OrderResponseDto> list(String userId, UserId customer) {
        if (customer != null) {
            return repository.findByUserIdOrderByIdAsc(customer).stream().map(OrderMapper::toResponse)
                    .collect(Collectors.toList());
        }
        List<OrderEntity> orders = userId == null
                ? repository.findAllByOrderByIdAsc()
                : repository.findByUserIdOrderByIdAsc(UserId.of(userId));
        return orders.stream().map(OrderMapper::toResponse).collect(Collectors.toList());
    }

    /** Largest page of GET /orders?page=&size= (spec 036). */
    public static final int MAX_PAGE_SIZE = 100;

    /**
     * Spec 036: one page of the orders, newest first (a customer only sees its own). The total tells the app how many
     * pages there are.
     */
    public OrderPage page(String userId, UserId customer, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [page, size]");
        }
        PageRequest request = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<OrderEntity> found = customer != null ? repository.findByUserId(customer, request)
                : userId != null ? repository.findByUserId(UserId.of(userId), request)
                : repository.findAll(request);
        return new OrderPage(found.getContent().stream().map(OrderMapper::toResponse).collect(Collectors.toList()),
                found.getTotalElements(), page);
    }

    /** A page of orders and the total of orders of the query. */
    @lombok.Value
    public static class OrderPage {
        List<OrderResponseDto> items;
        long total;
        int page;
    }

    public OrderResponseDto get(String id) {
        return get(id, null);
    }

    public OrderResponseDto get(String id, UserId customer) {
        return OrderMapper.toResponse(find(id, customer));
    }

    public OrderResponseDto cancel(String id) {
        return cancel(id, null, null);
    }

    public OrderResponseDto cancel(String id, UserId customer) {
        return cancel(id, null, customer);
    }

    /**
     * Before paying: releases the seats (no body needed). A PAID order (spec 033): only within the cancellation
     * window and with a reason; REFUNDED and the refund asked to the partner.
     */
    public OrderResponseDto cancel(String id, OrderCancelRequestDto request, UserId customer) {
        OrderEntity order = find(id, customer);
        if (order.getStatus() == OrderStatus.PAID) {
            return OrderMapper.toResponse(cancelPaid(order, request));
        }
        order.cancel(now());
        partnerClient.release(order.getPartnerId(), order.getReservationCode());
        return OrderMapper.toResponse(repository.save(order));
    }

    public OrderResponseDto pay(String id, OrderPaymentRequestDto payment) {
        return pay(id, payment, null);
    }

    /**
     * Spec 026: asks the partner to charge the order; the customer pays in the partner environment (checkout or PIX)
     * and the status comes by the partner events (or the reconciliation). Asking again on a PAYMENT_PENDING order
     * returns the same charge (D8). A charge already decided in the partner is applied at once.
     */
    public OrderResponseDto pay(String id, OrderPaymentRequestDto payment, UserId customer) {
        OrderEntity order = find(id, customer);
        if (order.getStatus() == OrderStatus.PAYMENT_PENDING) {
            return OrderMapper.toResponse(order);
        }
        order.ensurePayable();
        ensureAlive(order);
        /*spec 033: payment window before the end of the showtime and late entry accepted (D5)*/
        rules.checkPayment(order, Boolean.TRUE.equals(payment.getLateEntryAccepted()), now());
        PartnerCharge charge;
        try {
            charge = partnerClient.requestCharge(order.getPartnerId(), order.getReservationCode(), order.getTotal(),
                    ChargeMethod.valueOf(payment.getMethod()), rules.chargeDeadline(order));
        } catch (ApiException e) {
            if (e.getErrorCode() == ApiError.RESERVATION_EXPIRED.getErrorCode()) {
                throw expire(order);
            }
            throw e;
        }
        order.awaitCharge(charge, now());
        order = repository.save(order);
        log.info("Order " + order.getPublicId() + " waiting for the payment of charge " + charge.getChargeId()
                + " in the partner (" + charge.getMethod() + ")");
        if (charge.getStatus() != PartnerCharge.Status.PENDING) {
            order = events.applyCharge(order, charge);
        }
        return OrderMapper.toResponse(order);
    }

    private OrderEntity cancelPaid(OrderEntity order, OrderCancelRequestDto request) {
        if (request == null || request.getReason() == null) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [reason]");
        }
        rules.checkCustomerCancel(order, now());
        try {
            order.cancelPaidByCustomer(CustomerCancelReason.valueOf(request.getReason()), request.getComment(), now());
        } catch (IllegalArgumentException e) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [" + e.getMessage() + "]");
        }
        log.info("Order " + order.getPublicId() + " canceled by the customer after the payment ("
                + order.getCustomerCancelReason() + "); refund asked to the partner");
        return settlement.canceledByTheCustomer(repository.save(order));
    }

    /** An open order whose reservation is over is canceled (EXPIRED) and the seats released: 409 5013. */
    private void ensureAlive(OrderEntity order) {
        if (order.isExpired(now())) {
            throw expire(order);
        }
    }

    private ApiException expire(OrderEntity order) {
        settlement.expire(order);
        return new ApiException(ApiError.RESERVATION_EXPIRED);
    }

    private static OrderEntity sameRequest(OrderEntity order, UserId userId, PartnerId partnerId, ShowtimeId showtimeId,
                                           SeatSelection seats) {
        boolean same = order.getUserId().equals(userId) && order.getPartnerId().equals(partnerId)
                && order.getShowtimeId().equals(showtimeId)
                && order.getSeats().seats().containsAll(seats.seats()) && seats.size() == order.getSeats().size();
        if (!same) {
            throw new ApiException(ApiError.INVALID_DATA,
                    ApiError.INVALID_DATA.getMessage() + " [" + OrderKey.HEADER + " already used by another order]");
        }
        return order;
    }

    private static UserId buyer(String requestUserId, UserId customer) {
        if (customer == null) {
            if (requestUserId == null) {
                throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [userId]");
            }
            return UserId.of(requestUserId);
        }
        if (requestUserId != null && !requestUserId.equals(customer.value())) {
            throw new ApiException(ApiError.CUSTOMER_MISMATCH);
        }
        return customer;
    }

    private OrderEntity find(String id) {
        return repository.findByPublicId(id).orElseThrow(() -> new ApiException(ApiError.ORDER_NOT_FOUND));
    }

    /*An order of another customer is "not found" (does not reveal that it exists)*/
    private OrderEntity find(String id, UserId customer) {
        OrderEntity order = find(id);
        if (customer != null && !order.getUserId().equals(customer)) {
            throw new ApiException(ApiError.ORDER_NOT_FOUND);
        }
        return order;
    }

    private LocalDateTime now() {
        return settlement.now();
    }
}
