package com.huntercodexs.archdemo.partnersimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Reservation Request")
public class ReservationRequestDto {

    @Schema(example = "1", required = true)
    @NotNull
    private Long showtimeId;

    @Schema(description = "Seat codes (row + number)", example = "[\"F7\", \"F8\"]", required = true)
    @NotEmpty
    @Size(max = 10)
    private List<String> seats;
}
