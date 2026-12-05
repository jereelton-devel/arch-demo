package com.huntercodexs.cinegate.order.dto.internal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * Settlement of a payment, sent by CINEGATE-PAYMENT (callback, may be repeated).
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(name = "Payment Event", description = "Payment settled in CINEGATE-PAYMENT")
public class PaymentEventDto {

    @NotNull
    private Long paymentId;

    private Long orderId;

    @Schema(allowableValues = {"APPROVED", "REFUSED", "EXPIRED"}, required = true)
    @NotBlank
    private String status;

    private String transactionId;
    private String refusalReason;
    private LocalDateTime settledAt;
}
