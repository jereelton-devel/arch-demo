package com.huntercodexs.cinegate.order.dto;

import com.huntercodexs.cinegate.order.domain.CustomerCancelReason;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * Cancellation of an order (spec 033). Not needed before paying; required to cancel a PAID order (within the
 * cancellation window). The reason and the comment stay in the platform: the partner only gets the refund request.
 */
@Getter
@Setter
@NoArgsConstructor
@Schema(name = "OrderCancelRequest")
public class OrderCancelRequestDto {

    @Schema(description = "Required for a PAID order", example = "CHANGE_OF_PLANS",
            allowableValues = {"CHANGE_OF_PLANS", "WRONG_SHOWTIME", "WRONG_SEATS", "LATE_FOR_THE_SHOWTIME", "OTHER"})
    @Pattern(regexp = CustomerCancelReason.PATTERN)
    private String reason;

    @Schema(description = "Optional; required with OTHER. Do not write personal data", example = "Plans changed")
    @Size(max = 300)
    private String comment;
}
