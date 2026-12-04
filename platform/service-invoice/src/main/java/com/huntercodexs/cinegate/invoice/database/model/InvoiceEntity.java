package com.huntercodexs.cinegate.invoice.database.model;

import com.huntercodexs.cinegate.invoice.database.converter.InvoiceNumberConverter;
import com.huntercodexs.cinegate.invoice.database.converter.MoneyConverter;
import com.huntercodexs.cinegate.invoice.database.converter.OrderIdConverter;
import com.huntercodexs.cinegate.invoice.database.converter.PartnerIdConverter;
import com.huntercodexs.cinegate.invoice.domain.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * Invoice issued for an order (one per order). Immutable once issued (cancellation is out of scope).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "invoices")
@Table(name = "invoices", uniqueConstraints = {
        @UniqueConstraint(name = "uk_invoices_order", columnNames = "orderId"),
        @UniqueConstraint(name = "uk_invoices_number", columnNames = "number")})
public class InvoiceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Convert(converter = OrderIdConverter.class)
    @Column(nullable = false)
    private OrderId orderId;

    @Convert(converter = PartnerIdConverter.class)
    @Column(nullable = false)
    private PartnerId partnerId;

    @Convert(converter = MoneyConverter.class)
    @Column(nullable = false, precision = 10, scale = 2)
    private Money amount;

    @Column(nullable = false, length = 200)
    private String description;

    @Convert(converter = InvoiceNumberConverter.class)
    @Column(nullable = false, length = 30)
    private InvoiceNumber number;

    @Column(nullable = false, length = 20)
    private String verificationCode;

    @Column(nullable = false)
    private LocalDateTime issuedAt;

    public static InvoiceEntity issued(InvoiceDraft draft, IssuedInvoice issued, LocalDateTime now) {
        InvoiceEntity invoice = new InvoiceEntity();
        invoice.orderId = draft.getOrderId();
        invoice.partnerId = draft.getPartnerId();
        invoice.amount = draft.getAmount();
        invoice.description = draft.getDescription();
        invoice.number = issued.getNumber();
        invoice.verificationCode = issued.getVerificationCode();
        invoice.issuedAt = now;
        return invoice;
    }
}
