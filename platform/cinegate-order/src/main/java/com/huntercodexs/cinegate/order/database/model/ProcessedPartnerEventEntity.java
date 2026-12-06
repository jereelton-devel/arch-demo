package com.huntercodexs.cinegate.order.database.model;

import com.huntercodexs.cinegate.order.database.converter.PartnerIdConverter;
import com.huntercodexs.cinegate.order.domain.PartnerId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * Partner event already applied to the orders: a repeated delivery (same partner and eventId) is ignored.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "order_partner_events")
@Table(name = "order_partner_events",
        uniqueConstraints = @UniqueConstraint(name = "uk_order_partner_events", columnNames = {"partnerId", "eventId"}))
public class ProcessedPartnerEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Convert(converter = PartnerIdConverter.class)
    @Column(nullable = false, length = 36)
    private PartnerId partnerId;

    @Column(nullable = false, length = 100)
    private String eventId;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(nullable = false)
    private int orders;

    @Column(nullable = false)
    private LocalDateTime processedAt;

    public ProcessedPartnerEventEntity(PartnerId partnerId, String eventId, String type, int orders,
                                       LocalDateTime processedAt) {
        this.partnerId = partnerId;
        this.eventId = eventId;
        this.type = type;
        this.orders = orders;
        this.processedAt = processedAt;
    }
}
