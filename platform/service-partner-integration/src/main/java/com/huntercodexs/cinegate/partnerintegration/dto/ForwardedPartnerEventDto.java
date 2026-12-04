package com.huntercodexs.cinegate.partnerintegration.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Partner event forwarded to SERVICE-ORDER (POST .../service-order/api/internal/partner-events).
 */
@Getter
@Setter
@NoArgsConstructor
public class ForwardedPartnerEventDto {
    private String eventId;
    private Long partnerId;
    private String type;
    private String showtimeId;
    private String reservationCode;
    private List<String> seats;
    private LocalDateTime occurredAt;
}
