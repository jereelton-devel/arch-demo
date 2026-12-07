package com.huntercodexs.cinegate.order.dto;

import com.huntercodexs.cinegate.order.domain.PublicId;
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
            + "it is optional and, when sent, must be the customer (5021). Public id (UUID)",
            example = "3f2b8c1e-5d4a-4b6f-9e21-7c0d8a9b1f34")
    @Pattern(regexp = PublicId.PATTERN)
    private String userId;

    @Schema(description = "Cinema (CINEGATE-PARTNER-INTEGRATION), public id (UUID)", example = "3f2b8c1e-5d4a-4b6f-9e21-7c0d8a9b1f34",
            required = true)
    @NotNull
    @Pattern(regexp = PublicId.PATTERN)
    private String partnerId;

    @Schema(description = "Showtime id in the partner system", example = "1", required = true)
    @NotBlank
    @Pattern(regexp = ShowtimeId.FORMAT)
    private String showtimeId;

    @Schema(description = "Seat codes (row + number)", example = "[\"F7\", \"F8\"]", required = true)
    @NotEmpty
    @Size(max = 10)
    private List<String> seats;

    @Schema(description = "Spec 033: the customer knows the showtime has already started and accepts the late entry "
            + "(required after the start)")
    private Boolean lateEntryAccepted;
}
