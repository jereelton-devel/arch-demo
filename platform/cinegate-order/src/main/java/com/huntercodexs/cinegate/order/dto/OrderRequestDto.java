package com.huntercodexs.cinegate.order.dto;

import com.huntercodexs.cinegate.order.domain.ShowtimeId;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.*;
import java.util.List;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Order Request")
public class OrderRequestDto {

    @Schema(description = "Buyer (CINEGATE-USERS). Required for operators; for a logged customer (X-Customer-Id) "
            + "it is optional and, when sent, must be the customer (5021)", example = "1")
    @Positive
    private Long userId;

    @Schema(description = "Cinema (CINEGATE-PARTNER-INTEGRATION)", example = "1", required = true)
    @NotNull
    @Positive
    private Long partnerId;

    @Schema(description = "Showtime id in the partner system", example = "1", required = true)
    @NotBlank
    @Pattern(regexp = ShowtimeId.FORMAT)
    private String showtimeId;

    @Schema(description = "Seat codes (row + number)", example = "[\"F7\", \"F8\"]", required = true)
    @NotEmpty
    @Size(max = 10)
    private List<String> seats;
}
