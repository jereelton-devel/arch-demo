package com.huntercodexs.cinegate.order.dto.internal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Partner event forwarded by CINEGATE-PARTNER-INTEGRATION (signature already verified there; may be repeated).
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(name = "Partner Event", description = "Event of a partner system, forwarded by CINEGATE-PARTNER-INTEGRATION")
public class PartnerEventDto {

    @NotBlank
    @Size(max = 100)
    private String eventId;

    /*public id of the partner (spec 025)*/
    @NotNull
    private String partnerId;

    @Schema(allowableValues = {"RESERVATION_EXPIRED", "RESERVATION_RELEASED", "SHOWTIME_CANCELED", "SEATS_CHANGED",
            "CHARGE_PAID", "CHARGE_REFUSED", "CHARGE_EXPIRED", "CHARGE_REFUNDED", "INVOICE_ISSUED",
            "INVOICE_CANCELED"},
            required = true)
    @NotBlank
    private String type;

    private String showtimeId;
    private String reservationCode;
    private List<String> seats;
    private LocalDateTime occurredAt;
    /*CHARGE_* and INVOICE_* (specs 026 and 018)*/
    private Charge charge;

    @Getter
    @Setter
    @ToString
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Charge {
        private String chargeId;
        private String method;
        private BigDecimal amount;
        private String transactionId;
        private LocalDateTime paidAt;
        private String invoiceNumber;
    }
}
