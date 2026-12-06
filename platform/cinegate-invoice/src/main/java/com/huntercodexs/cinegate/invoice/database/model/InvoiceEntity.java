package com.huntercodexs.cinegate.invoice.database.model;

import com.huntercodexs.cinegate.invoice.domain.PublicId;
import com.huntercodexs.cinegate.invoice.database.converter.EncryptedCpfConverter;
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
import java.util.Optional;

/**
 * Invoice issued for an order (one per order). Immutable once issued (cancellation is out of scope). The buyer
 * (spec 016) is optional; its CPF is encrypted in the column (AES-256-GCM).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "invoices")
@Table(name = "invoices", uniqueConstraints = {
        @UniqueConstraint(name = "uk_invoices_public_id", columnNames = "publicId"),
        @UniqueConstraint(name = "uk_invoices_order", columnNames = "orderId"),
        @UniqueConstraint(name = "uk_invoices_number", columnNames = "number")})
public class InvoiceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*Spec 025: the only id that leaves this database*/
    @Column(nullable = false, length = 36, updatable = false)
    private String publicId = PublicId.newId();

    @Convert(converter = OrderIdConverter.class)
    @Column(nullable = false, length = 36)
    private OrderId orderId;

    @Convert(converter = PartnerIdConverter.class)
    @Column(nullable = false, length = 36)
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

    @Column(length = Buyer.NAME_MAX)
    private String buyerName;

    @Convert(converter = EncryptedCpfConverter.class)
    @Column(length = 120)
    private Cpf buyerDocument;

    public static InvoiceEntity issued(InvoiceDraft draft, IssuedInvoice issued, LocalDateTime now) {
        InvoiceEntity invoice = new InvoiceEntity();
        invoice.orderId = draft.getOrderId();
        invoice.partnerId = draft.getPartnerId();
        invoice.amount = draft.getAmount();
        invoice.description = draft.getDescription();
        invoice.number = issued.getNumber();
        invoice.verificationCode = issued.getVerificationCode();
        invoice.issuedAt = now;
        if (draft.hasBuyer()) {
            invoice.buyerName = draft.getBuyer().name();
            invoice.buyerDocument = draft.getBuyer().document();
        }
        return invoice;
    }

    public Optional<Buyer> buyer() {
        return buyerDocument == null ? Optional.empty() : Optional.of(Buyer.of(buyerName, buyerDocument));
    }

    public boolean issuedOnBehalfOf(PartnerId partner) {
        return partnerId.equals(partner);
    }
}
