package com.huntercodexs.cinegate.partnerintegration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.List;

/**
 * Event sent by a partner system (body of POST /partners/events). Signed: X-Timestamp + X-Signature.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Partner Event")
public class PartnerEventDto {

    @Schema(description = "Unique id of the event (a repeated delivery is ignored)", example = "6f1c2c1e-0d5a-4f0b-9d63-6f7d2b1f0a11", required = true)
    private String eventId;

    @Schema(example = "RESERVATION_EXPIRED", required = true,
            allowableValues = {"RESERVATION_EXPIRED", "RESERVATION_RELEASED", "SHOWTIME_CANCELED", "SEATS_CHANGED",
                    "CHARGE_PAID", "CHARGE_REFUSED", "CHARGE_EXPIRED", "CHARGE_REFUNDED", "INVOICE_ISSUED",
                    "INVOICE_CANCELED"})
    private String type;

    @Schema(description = "ISO-8601 UTC", example = "2026-12-03T12:00:00Z", required = true)
    private String occurredAt;

    @Schema(description = "Optional: when sent, must be the id (UUID) of the partner of the credential",
            example = "3f2b8c1e-5d4a-4b6f-9e21-7c0d8a9b1f34")
    private String partnerId;

    @Schema(description = "Showtime id in the partner system", example = "1", required = true)
    private String showtimeId;

    @Schema(description = "Required by RESERVATION_*, CHARGE_* and INVOICE_* events")
    private String reservationCode;

    @Schema(description = "Required by SEATS_CHANGED", example = "[\"C3\", \"C4\"]")
    private List<String> seats;

    @Schema(description = "Required by CHARGE_* and INVOICE_* events (specs 026 and 018)")
    private PartnerEventChargeDto charge;
}
